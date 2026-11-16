#!/usr/bin/env python3
"""
Synthetic branch / card-network traffic for UAT (OPS-1190).

Replays a production-like mix of teller deposits and withdrawals, staff
transfers and card authorisations against a running instance, so batch jobs,
investigations and fixes happen while the ledger is moving -- like they would in
production.

Since 4.8 it also behaves like the card network's clearing: POS authorisations are
settled a few minutes later in batches (POST /api/network/settlement), sometimes for
a slightly different amount (tips). The tellers it uses open their tills first.

    python3 ops/traffic/branch_traffic.py                      # ~40 req/min until Ctrl+C
    python3 ops/traffic/branch_traffic.py --rate 120 --minutes 30
    python3 ops/traffic/branch_traffic.py --dry-run            # print what it would send
    python3 ops/traffic/branch_traffic.py --settle-after 60    # settle POS auths after ~1 minute

The account and card lists are fetched once from the admin APIs (slow on UAT -- that
is a known issue, see CBS-2118) and cached in data/uat/traffic-cache.json. Delete the
file after a refresh.

Python 3.6+, standard library only.
"""
import argparse
import base64
import json
import os
import random
import sys
import time
import urllib.error
import urllib.request

STAFF = [("teller1", "teller123"), ("teller2", "teller123")]
# drawer each teller opens if they have no till yet today (UAT tills: <branch>-T0<n>)
TILLS = {"teller1": "101-T01", "teller2": "102-T02"}
TIP_MERCHANTS = ("BURGER SHACK", "PIZZA PALACE", "STARBUCKS 8812", "UBER *TRIP", "HOTEL BAYSIDE")
SUPERVISOR = ("admin", "admin123")
NETWORK = ("cardnet", "cardnet123")

# weights per minute of production traffic, from the March 2026 channel report
MIX = [
    ("card", 55),
    ("deposit", 18),
    ("withdraw", 12),
    ("transfer", 12),
    ("large_cash", 2),
    ("large_withdrawal", 1),
]

MERCHANTS = ["FRESHMART #0142", "SHELL 0441", "AMZN Mktp", "STARBUCKS 8812", "UBER *TRIP", "CITY PARKING",
             "PHARMA PLUS", "BURGER SHACK", "WALMART 2231", "TARGET 0912", "COSTCO WHSE", "TRANSIT AUTH",
             "PIZZA PALACE", "TECHWORLD", "HOTEL BAYSIDE", "CORNER STORE"]

CACHE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "data", "uat", "traffic-cache.json")


class Client(object):
    def __init__(self, base_url, dry_run=False, timeout=60):
        self.base_url = base_url.rstrip("/")
        self.dry_run = dry_run
        self.timeout = timeout

    def call(self, method, path, creds, body=None):
        if self.dry_run and method != "GET":
            print("DRY  %s %s as %s %s" % (method, path, creds[0], json.dumps(body)))
            return 200, {}
        data = None if body is None else json.dumps(body).encode("utf-8")
        req = urllib.request.Request(self.base_url + path, data=data, method=method)
        token = base64.b64encode(("%s:%s" % creds).encode("utf-8")).decode("ascii")
        req.add_header("Authorization", "Basic " + token)
        req.add_header("Content-Type", "application/json")
        req.add_header("Accept", "application/json")
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                raw = resp.read()
                return resp.status, (json.loads(raw.decode("utf-8")) if raw else {})
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                return e.code, json.loads(raw.decode("utf-8"))
            except ValueError:
                return e.code, {"raw": raw[:200].decode("utf-8", "replace")}
        except (urllib.error.URLError, OSError) as e:
            return 0, {"error": str(e)}


def load_reference_data(client, refresh):
    if not refresh and os.path.exists(CACHE):
        with open(CACHE) as f:
            data = json.load(f)
        print("Using cached reference data (%d accounts, %d cards) from %s"
              % (len(data["accounts"]), len(data["cards"]), os.path.normpath(CACHE)))
        return data

    print("Fetching account list (this can take a minute on UAT)...")
    t = time.time()
    status, accounts = client.call("GET", "/api/accounts", SUPERVISOR)
    if status != 200:
        sys.exit("Could not list accounts: HTTP %s %s" % (status, accounts))
    print("  %d accounts in %.1fs" % (len(accounts), time.time() - t))

    print("Fetching card list...")
    t = time.time()
    status, cards = client.call("GET", "/api/cards", SUPERVISOR)
    if status != 200:
        sys.exit("Could not list cards: HTTP %s %s" % (status, cards))
    print("  %d cards in %.1fs" % (len(cards), time.time() - t))

    data = {
        "accounts": [a["accountNumber"] for a in accounts if a.get("status") == "ACTIVE"],
        "current": [a["accountNumber"] for a in accounts
                    if a.get("status") == "ACTIVE" and a.get("accountType") == "CURRENT"],
        "cards": [c["cardNumber"] for c in cards if c.get("status") == "ACTIVE"],
    }
    try:
        os.makedirs(os.path.dirname(CACHE), exist_ok=True)
        with open(CACHE, "w") as f:
            json.dump(data, f)
    except OSError:
        pass
    return data


def open_tills(client):
    for creds in STAFF:
        status, body = client.call("GET", "/api/tills/mine", creds)
        if status == 200 and body:
            print("%s: till %s already open" % (creds[0], body.get("tillCode")))
            continue
        code = TILLS.get(creds[0])
        status, body = client.call("POST", "/api/tills/open?tillCode=%s&openingCash=8000" % code, creds)
        if status == 200:
            print("%s: opened till %s with 8000.00" % (creds[0], code))
        else:
            print("%s: could not open till %s (HTTP %s %s) - cash will not be recorded against a till"
                  % (creds[0], code, status, body.get("message") or body))


class Clearing(object):
    """Collects approved POS authorisations and sends them back as settlement records."""

    def __init__(self, client, settle_after, enabled=True):
        self.client = client
        self.settle_after = settle_after
        self.enabled = enabled
        self.pending = []
        self.last_run = time.time()

    def track(self, req, body):
        if self.enabled and req.get("channel") == "POS" and body.get("approved") and body.get("authCode"):
            self.pending.append((time.time(), req["cardNumber"], body["authCode"], req["amount"], req["merchant"]))

    def maybe_settle(self, quiet):
        if not self.enabled or time.time() - self.last_run < 60:
            return None
        self.last_run = time.time()
        cutoff = time.time() - self.settle_after
        due = [p for p in self.pending if p[0] <= cutoff]
        if not due:
            return None
        self.pending = [p for p in self.pending if p[0] > cutoff]
        records = []
        for _, card, code, amt, merchant in due:
            if merchant in TIP_MERCHANTS and random.random() < 0.4:
                amt = round(amt * random.uniform(1.10, 1.20), 2)
            records.append({"cardNumber": card, "authCode": code, "amount": amt, "merchant": merchant})
        status, body = self.client.call("POST", "/api/network/settlement", NETWORK, records)
        if not quiet:
            print("%s %-16s %3s %d records, matched %s, force-posted %s" % (
                time.strftime("%H:%M:%S"), "settlement", status, len(records), body.get("matched"),
                body.get("forcePosted")))
        return status


def amount(lo, hi, skew=3.0):
    """Mostly small amounts with a long tail, like real retail traffic."""
    return round(lo + (hi - lo) * (random.random() ** skew), 2)


def one_request(client, ref, kind, clearing=None):
    teller = random.choice(STAFF)
    if kind == "card":
        req = {"cardNumber": random.choice(ref["cards"]), "amount": amount(2, 400),
               "merchant": random.choice(MERCHANTS), "channel": "ATM" if random.random() < 0.15 else "POS"}
        status, body = client.call("POST", "/api/network/authorize", NETWORK, req)
        if clearing is not None:
            clearing.track(req, body)
        return status, body
    if kind == "deposit":
        req = {"accountNumber": random.choice(ref["accounts"]), "amount": amount(10, 3000),
               "remarks": random.choice(["", "", "Cash deposit", "Takings", "Rent received"]), "channel": "BRANCH"}
        return client.call("POST", "/api/transactions/deposit", teller, req)
    if kind == "withdraw":
        req = {"accountNumber": random.choice(ref["accounts"]), "amount": amount(20, 1500),
               "remarks": "", "channel": "BRANCH"}
        return client.call("POST", "/api/transactions/withdraw", teller, req)
    if kind == "transfer":
        src, dst = random.sample(ref["current"], 2)
        req = {"fromAccount": src, "toAccount": dst, "amount": amount(5, 2500),
               "remarks": random.choice(["Rent", "Invoice", "Thanks", "Loan repayment", ""])}
        return client.call("POST", "/api/transactions/transfer", teller, req)
    if kind == "large_cash":
        req = {"accountNumber": random.choice(ref["accounts"]), "amount": round(random.uniform(9000, 14000), 2),
               "remarks": "Cash deposit", "channel": "BRANCH"}
        return client.call("POST", "/api/transactions/deposit", teller, req)
    if kind == "large_withdrawal":
        req = {"accountNumber": random.choice(ref["accounts"]), "amount": round(random.uniform(5000, 12000), 2),
               "remarks": "Cash withdrawal", "channel": "BRANCH"}
        return client.call("POST", "/api/transactions/withdraw", teller, req)
    raise ValueError(kind)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--base-url", default=os.environ.get("CBS_URL", "http://localhost:8080"))
    p.add_argument("--rate", type=float, default=40, help="requests per minute (default 40)")
    p.add_argument("--minutes", type=float, default=0, help="stop after N minutes (default: run until Ctrl+C)")
    p.add_argument("--refresh-cache", action="store_true", help="re-fetch accounts and cards")
    p.add_argument("--dry-run", action="store_true")
    p.add_argument("--seed", type=int, default=None)
    p.add_argument("--quiet", action="store_true", help="only print the per-minute summary")
    p.add_argument("--settle-after", type=float, default=300,
                   help="seconds before an approved POS authorisation is settled (default 300)")
    p.add_argument("--no-settlement", action="store_true", help="never send settlement records")
    p.add_argument("--no-tills", action="store_true", help="don't open teller tills at start")
    args = p.parse_args()

    if args.seed is not None:
        random.seed(args.seed)

    client = Client(args.base_url, dry_run=args.dry_run)
    ref = load_reference_data(client, args.refresh_cache)
    if len(ref["current"]) < 2 or not ref["cards"]:
        sys.exit("Not enough active accounts/cards to generate traffic -- is this the UAT database?")

    if not args.dry_run and not args.no_tills:
        open_tills(client)
    clearing = Clearing(client, args.settle_after, enabled=not (args.no_settlement or args.dry_run))

    kinds = [k for k, w in MIX for _ in range(w)]
    interval = 60.0 / args.rate
    stop_at = time.time() + args.minutes * 60 if args.minutes else None
    window_start = time.time()
    stats = {}

    print("Sending ~%.0f req/min to %s (Ctrl+C to stop)" % (args.rate, args.base_url))
    try:
        while stop_at is None or time.time() < stop_at:
            started = time.time()
            kind = random.choice(kinds)
            status, body = one_request(client, ref, kind, clearing)
            took = time.time() - started
            key = (kind, status)
            stats[key] = stats.get(key, 0) + 1
            if not args.quiet:
                detail = body.get("message") or body.get("status") or body.get("responseCode") or body.get("error") or ""
                print("%s %-16s %3s %6.0fms %s" % (time.strftime("%H:%M:%S"), kind, status, took * 1000, str(detail)[:80]))
            settled = clearing.maybe_settle(args.quiet)
            if settled is not None:
                stats[("settlement", settled)] = stats.get(("settlement", settled), 0) + 1
            if time.time() - window_start >= 60:
                summary = ", ".join("%s/%s=%d" % (k, s, n) for (k, s), n in sorted(stats.items()))
                print("--- last minute: %s" % summary)
                stats.clear()
                window_start = time.time()
            # jitter so requests don't arrive in lock-step
            time.sleep(max(0.0, random.expovariate(1.0 / interval) - took))
    except KeyboardInterrupt:
        print("\nStopped.")


if __name__ == "__main__":
    main()

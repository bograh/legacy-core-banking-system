# 5. REST API

Base path `/api`. JSON in and out (`Content-Type: application/json`). Dates are `yyyy-MM-dd`,
timestamps `yyyy-MM-dd'T'HH:mm:ss` (or `yyyy-MM-dd HH:mm:ss` in `Views` maps). Money is a JSON number
with two decimals.

## Conventions

- **Authentication:** HTTP Basic (`curl -u user:password`) or the web session. `/api/**` is exempt from
  CSRF. Unauthenticated calls get **401**.
- **Authorisation:** URL rules in [Security](08-security.md), plus ownership checks in the controllers:
  customers can only see and act on their own customers, accounts, cards, loans, deposits, payees and
  payments; staff can act on anyone's. A failed check is **403**.
- **Errors:** business rule violations return **400** with
  `{"status":400,"error":"Bad Request","message":"...","timestamp":"..."}` (`GlobalExceptionHandler`).
  Unknown account numbers give **404** (`AccountNotFoundException`), access denied **403**, and bean
  validation failures 400 "Validation failed".
- **Maker-checker:** operations that need a second approver return **202 Accepted** with the approval
  request (or its id) instead of doing the work.
- Examples use the dev users (see [Security](08-security.md#users)) and port 8080.

## Accounts and customers

| Method and path | Who | Description |
|---|---|---|
| `GET /api/accounts` | staff: all; customer: own | list accounts (`AccountDTO`) |
| `GET /api/accounts/{n}` | owner, staff | one account |
| `GET /api/accounts/{n}/transactions?page=0&size=50` | owner, staff | ledger history, newest first |
| `POST /api/accounts` | staff | open an account. Body `{"customerId":1,"accountType":"SAVINGS","initialDeposit":250,"overdraftLimit":null}` → 201 |
| `POST /api/accounts/{n}/overdraft` | staff | body `{"limit":"1500"}` → 202, `OVERDRAFT_CHANGE` request |
| `POST /api/accounts/{n}/freeze?reason=` | staff | freeze now |
| `POST /api/accounts/{n}/unfreeze?reason=` | staff | → 202, `ACCOUNT_UNFREEZE` request |
| `POST /api/accounts/{n}/close?reason=` | staff | → 202, `ACCOUNT_CLOSURE` request |
| `GET /api/accounts/{n}/statement?from=&to=` | owner, staff | statement (`StatementDTO`: lines, totals, closing balance); default the last 30 days |
| `GET /api/customers` | TELLER, ADMIN | all customers (`CustomerDto`) |
| `GET /api/customers/{id}` | TELLER, ADMIN | one customer |
| `POST /api/customers` | TELLER, ADMIN | create. Body `CustomerDto`: `firstName`, `lastName`, `email`, `phone`, `username`, `kycStatus` |

`AccountDTO` fields: `accountNumber`, `accountType`, `ownerName`, `customerNumber`, `status`, `balance`,
`formattedBalance`, `heldAmount`, `availableBalance`, `overdraftLimit`, `interestRate`, `currency`,
`openedDate`.

## Cash, transfers and reversals

| Method and path | Who | Description |
|---|---|---|
| `POST /api/transactions/deposit` | TELLER, ADMIN | body `{"accountNumber":"1002003001","amount":500,"remarks":"..."}` |
| `POST /api/transactions/withdraw` | TELLER, ADMIN | same body. 5,000.00 or more → 202 `{"status":"PENDING_APPROVAL","approvalId":n}` |
| `POST /api/transactions/transfer` | owner of `fromAccount`, staff | body `{"fromAccount":"...","toAccount":"...","amount":100,"remarks":"..."}` → `{"reference","status":"COMPLETED","amount"}` |
| `POST /api/transactions/reversals` | TELLER, ADMIN | body `{"reference":"TXN...","reason":"..."}` → 202, `REVERSAL` request |

## Holds

| Method and path | Who | Description |
|---|---|---|
| `GET /api/holds?accountNumber=` | TELLER, ADMIN | holds on an account |
| `POST /api/holds` | TELLER, ADMIN | body `{"accountNumber","amount","holdType":"MANUAL\|LEGAL","reason","expiryDate":"yyyy-MM-dd"}` |
| `POST /api/holds/{id}/release` | TELLER, ADMIN | release a hold |

The account screen releases holds through `AccountServicingService` (legal holds go to approval); see
[Web screens](06-web-screens.md).

## Payees, payments and standing orders

| Method and path | Who | Description |
|---|---|---|
| `GET /api/beneficiaries` | customer | own payees (with `activeFrom`, `coolingOff`) |
| `POST /api/beneficiaries[?customerId=]` | customer; staff with `customerId` | body `{"nickname","bankCode","accountNumber","accountName"}` → 201 |
| `PUT /api/beneficiaries/{id}` | owner, staff | change any of the same fields |
| `DELETE /api/beneficiaries/{id}` | owner, staff | → 204 |
| `POST /api/payments/external` | owner of `fromAccount`, staff | body `{"requestId":"<unique; reuse on retry>","fromAccount","beneficiaryId","amount","reference"}` → 202 with the payment; `status` is `PENDING`, or `HELD` at 5,000.00 or more |
| `GET /api/payments` | staff: latest 100; customer: own | payments |
| `GET /api/payments/{paymentRef}` | owner, staff | one payment |
| `GET /api/standing-orders` | staff: all; customer: own | standing orders |
| `POST /api/standing-orders` | owner of `fromAccount`, staff | body `{"fromAccount","toAccount" or "beneficiaryId","amount","dayOfMonth","startDate","endDate","reference"}` → 201 |
| `PUT /api/standing-orders/{id}` | owner, staff | body with any of `amount`, `dayOfMonth`, `endDate` (`""` clears it) |
| `POST /api/standing-orders/{id}/pause`, `/resume` | owner, staff | pause or resume |
| `DELETE /api/standing-orders/{id}` | owner, staff | cancel |

Payment response (`Views.payment`): `paymentRef`, `requestId`, `fromAccount`, `bankCode`,
`beneficiaryAccount`, `beneficiaryName`, `amount`, `fee`, `reference`, `status`, `returnReason`,
`createdAt`.

## Cards and the card network

| Method and path | Who | Description |
|---|---|---|
| `GET /api/cards` | staff: all; customer: own | cards (`Views.card`) |
| `POST /api/cards` | staff | issue: body `{"accountNumber":"..."}` → 201 |
| `GET /api/cards/{cardNumber}/transactions` | owner, staff | latest 50 card transactions |
| `POST /api/cards/{cardNumber}/activate` | owner, staff | activate |
| `POST /api/cards/{cardNumber}/block` | owner, staff | block (optional `reason`, recorded as "Bank: ..." or "Customer: ...") |
| `POST /api/cards/{cardNumber}/unblock` | staff | unblock |
| `PUT /api/cards/{cardNumber}/limit` | staff | body `{"dailyLimit":"2500"}`. Lower → 200; higher → 202, `CARD_LIMIT` request |
| `POST /api/network/authorize` | NETWORK | body `{"cardNumber","amount","merchant","channel":"POS\|ATM\|ECOM"}` → `{"approved","responseCode","message","authCode"}` |
| `POST /api/network/settlement` | NETWORK | body `[{"cardNumber","authCode","amount","merchant"}, ...]` → summary of settled / force-posted records |

Response codes: 00 approved, 13 invalid amount, 14 invalid card, 51 insufficient funds, 54 expired card,
61 daily limit exceeded, 62 restricted card (not active, account not active, online purchases off).

## Loans

| Method and path | Who | Description |
|---|---|---|
| `GET /api/loans/products` | authenticated | active products |
| `GET /api/loans` | staff: all; customer: own | loans |
| `GET /api/loans/{loanNumber}` | owner, staff | loan with its schedule |
| `POST /api/loans/apply` | owner of the account, staff | body `{"productCode","accountNumber","amount","termMonths","purpose"}` → 202 with `approvalId` |
| `POST /api/loans/{loanNumber}/repay` | owner, staff | body `{"amount":"500","fromAccount":"optional"}` |
| `GET /api/loans/{loanNumber}/payoff-quote?date=` | owner, staff | quote: `arrears`, `principal`, `interestFrom`, `interestDays`, `interest`, `earlyRepaymentFee`, `total` (date defaults to today) |
| `POST /api/loans/{loanNumber}/payoff` | owner, staff | body `{}` or `{"fromAccount":"..."}`: pays off today at the quote |

## Term deposits

| Method and path | Who | Description |
|---|---|---|
| `GET /api/term-deposits/rates` | authenticated | rate card: months → rate |
| `GET /api/term-deposits` | staff: all; customer: own | deposits |
| `GET /api/term-deposits/{n}` | owner, staff | one deposit |
| `POST /api/term-deposits` | owner of the account, staff | body `{"accountNumber","amount","termMonths","autoRenew"}` → 201 |
| `POST /api/term-deposits/{n}/break` | owner, staff | → 202 with `approvalId`, `TD_BREAK` request |

## Approvals

| Method and path | Who | Description |
|---|---|---|
| `GET /api/approvals` | TELLER, ADMIN | pending requests, oldest first |
| `GET /api/approvals/recent` | TELLER, ADMIN | latest 50 requests |
| `POST /api/approvals/{id}/approve?comment=` | TELLER, ADMIN | approve and execute (not your own request; within your approval limit) |
| `POST /api/approvals/{id}/reject?comment=` | TELLER, ADMIN | reject |

## Tills

| Method and path | Who | Description |
|---|---|---|
| `GET /api/tills/mine` | TELLER, ADMIN | your open till (204 if none) |
| `GET /api/tills/mine/movements` | TELLER, ADMIN | its movements |
| `POST /api/tills/open?tillCode=101-T01&openingCash=5000` | TELLER, ADMIN | open |
| `POST /api/tills/vault?direction=IN\|OUT&amount=&reference=` | TELLER, ADMIN | vault transfer |
| `POST /api/tills/close?declaredCash=` | TELLER, ADMIN | close; variance journalled |
| `GET /api/tills?date=` | TELLER, ADMIN | all tills for a date |

## Admin API

Back-office endpoints under `/api/admin`, for ADMIN users.

| Method and path | Description |
|---|---|
| `GET /api/admin/audit` | latest 100 audit entries |
| `GET /api/admin/audit/{entityType}/{entityId}` | audit trail of one entity |
| `POST /api/admin/interest/run` | run month-end interest now |
| `GET /api/admin/interest/runs` | interest runs |
| `POST /api/admin/eod/run?date=` | run end of day (default today) |
| `GET /api/admin/eod/runs` | EOD runs |
| `GET /api/admin/gl/trial-balance?asOf=` | trial balance |
| `GET /api/admin/gl/reconciliation?date=` | ledger vs GL 2000 movement for a day |
| `GET /api/admin/aml/alerts` | open AML alerts |
| `POST /api/admin/aml/alerts/{id}/review?outcome=CLEARED\|ESCALATED` | review an alert |
| `POST /api/admin/recon/run?date=` | run reconciliation |
| `GET /api/admin/recon/runs` | reconciliation runs |
| `GET /api/admin/recon/breaks?status=` | breaks |
| `POST /api/admin/recon/breaks/{id}/resolve?note=` | resolve a break |
| `GET /api/admin/calendar?year=` | bank holidays |
| `POST /api/admin/calendar?date=&name=` | add a holiday |
| `GET /api/admin/calendar/business-day?date=` | is it a business day, and the next one |

## Endpoints that are web pages, not JSON

Statement downloads are served by a web controller but work with HTTP Basic too:

```bash
curl -u jdoe:password -o oct.csv \
  "localhost:8080/accounts/1002003001/statement/download?format=csv&from=2026-10-01&to=2026-10-31"
```

## Examples

```bash
# balance and history
curl -u jdoe:password localhost:8080/api/accounts/1002003001
curl -u jdoe:password "localhost:8080/api/accounts/1002003001/transactions?page=0&size=10"

# teller cash
curl -u teller1:teller123 -H 'Content-Type: application/json' \
     -d '{"accountNumber":"1002003001","amount":250,"remarks":"Cash"}' localhost:8080/api/transactions/deposit

# a payment held for approval, then approved by another teller
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"requestId":"rent-2026-11","fromAccount":"1002003001","beneficiaryId":1,"amount":5000,"reference":"Rent"}' \
     localhost:8080/api/payments/external
curl -u teller1:teller123 localhost:8080/api/approvals
curl -u teller2:teller123 -X POST "localhost:8080/api/approvals/2/approve?comment=Called%20customer"

# card network
curl -u cardnet:cardnet123 -H 'Content-Type: application/json' \
     -d '{"cardNumber":"4000123412341234","amount":42.10,"merchant":"CORNER GROCERY","channel":"POS"}' \
     localhost:8080/api/network/authorize
curl -u cardnet:cardnet123 -H 'Content-Type: application/json' \
     -d '[{"cardNumber":"4000123412341234","authCode":"<from above>","amount":42.10,"merchant":"CORNER GROCERY"}]' \
     localhost:8080/api/network/settlement

# loan payoff
curl -u kmensah:password "localhost:8080/api/loans/LN20261107/payoff-quote?date=2026-12-01"
```

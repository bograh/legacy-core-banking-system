# UAT runbook

UAT is the closest thing we have to production. It runs the same build against a masked,
production-sized copy of the data. Treat it like production: changes are real and they stay.

## The environment

| | |
|---|---|
| Database | H2 file database, `data/uat/cbs.mv.db` (~300 MB) |
| Schema | `db/uat/schema-h2.sql`, owned by the DBA team. The app runs with `ddl-auto=validate` |
| Data | `src/main/resources/data.sql` (fixture customers) + `db/uat/volume-data.sql` (volume set, OPS-1184) + `db/uat/volume-data-4.8.sql` (seven weeks of 4.8 in production) |
| App | `mvn spring-boot:run -Dspring-boot.run.profiles=uat` |
| SQL access | JDBC `jdbc:h2:file:./data/uat/cbs;AUTO_SERVER=TRUE`, user `sa`, no password (run from the repo root) or <http://localhost:8080/h2-console> |
| Users | Same in-memory users as dev (see README) |

`AUTO_SERVER=TRUE` lets a SQL client and the application share the database. If either one holds a
long transaction or a table lock, the other one waits.

### What's in it

Dates are relative to the day the database was refreshed, so the data ages after that.

| Area | Approx. rows |
|---|---|
| Customers | 20,000 (about 1 in 16 is a business) |
| Accounts | 30,000 |
| Ledger (`ACCT_TXN`) | 1.4 million, since the Oct 2023 GL go-live |
| Loans / instalments | 1,700 / 65,000 |
| Term deposits | 1,900 |
| Cards / card transactions | 8,000 / 16,000 |
| Beneficiaries / standing orders / external payments | 20,000 / 6,800 / 92,000 |
| Holds, AML alerts, approvals | 700 (+ ~2,300 card authorisation holds) / 3,300 / 1,750 |
| Audit log | 50,000 |
| Teller tills / till movements (since 4.8) | ~290 / ~10,000 |
| Reversals (since 4.8) | ~160 ledger rows |

Most accounts have a few dozen ledger rows. A few hundred have thousands, mostly business current
accounts. To find the busy ones:

```sql
SELECT a.ACCOUNT_NUMBER, c.FIRST_NAME, COUNT(*) AS ROWS
FROM ACCT_TXN t JOIN ACCOUNT a ON a.ID = t.ACCOUNT_ID JOIN CUSTOMER c ON c.ID = a.CUSTOMER_ID
GROUP BY a.ACCOUNT_NUMBER, c.FIRST_NAME ORDER BY ROWS DESC LIMIT 20;
```

### Known data characteristics (DQ-2025-03)

These are real properties of the production data and are **not** defects to fix in UAT:

- **Mainframe-migrated customers** (`CUSTOMER_NO` starting `MF`, created 2016-04-30 03:12:41). Their
  names are upper case, and many have no email or phone. Some have date of birth `1900-01-01`
  (unknown at migration) and KYC status `LEGACY`. Account open dates go back to the 1990s.
- **`DORMANT` account status.** This is the old mainframe flag. It was never mapped to a CBS status
  (CBS-1702).
- **Duplicate customers.** The same person was onboarded twice under different customer numbers.
  This was never remediated.
- **Formatting:** trailing spaces in some surnames, non-ASCII names (`Nguyễn`, `Zoë`, `Ødegaard`), at
  least five different phone formats, and a shared placeholder email `noemail@hpb.local`.
- **Ledger history starts in Oct 2023.** Accounts opened before then start with a
  `Balance b/f (history before 02/10/2023 archived)` row.
- **GL posting backlog.** End of day has not run for the last week of the snapshot (suspended after an
  infrastructure incident). Those ledger rows have no `GL_POSTED_AT`.
- **Unarranged overdrafts.** Some current accounts are below their overdraft limit.
- **RELIEF20.** The 2020 relief loan book has run off. The product is closed to new lending.

### Release 4.8 in the data

4.8.0 went live on **2026-09-29** (CR-2026-088). Data from before that date has none of the 4.8
fields, exactly like production:

- **Value dates** are null on ledger entries and payments booked before go-live (the booking date
  applies).
- **Card transactions** before go-live have no `STATUS` or `AUTH_CODE` (they were debited at
  authorisation). Since go-live, POS purchases settle the next day. Authorisations from the last ~36
  hours are still `AUTHORISED` and hold funds (`ACCOUNT_HOLD.HOLD_TYPE = 'CARD'`) until the clearing
  file arrives.
- **Tills** exist for `teller1`-`teller9` since go-live (branches 101-105, drawer `<branch>-T0<n>`).
  Today's tills are open, except for `teller1` and `teller2`, which the traffic generator opens. A few
  tills from earlier days were never closed.
- **Reversals** since go-live: `ACCT_TXN.REVERSAL_OF_ID` / `REVERSED_BY_ID`, with the matching
  `REVERSAL` approval requests.

### Release 4.9 (in business testing)

UAT has been running **4.9.0** since 2026-11-10 for business testing; production is still on 4.8
until the go-live planned for 2026-11-30. 4.9 needs no schema change (CR not required), so the
dataset is the same. The volume data has no 4.9 activity. The new approval types (`KYC_VERIFICATION`,
`ACCOUNT_UNFREEZE`, `ACCOUNT_CLOSURE`, `HOLD_RELEASE`, `LARGE_PAYMENT`, `CARD_LIMIT`) only appear once
testers use them, and so do `HELD` / `REJECTED` external payments. Test scripts: Branch Ops BO-UAT-11 to
BO-UAT-24, fraud FR-UAT-03.
- **Bank holidays** for 2025 and 2026 are loaded (`BANK_HOLIDAY`). 2027 is not loaded yet; Operations
  normally does that in December.
- **Reconciliation** has no history: it was never scheduled in UAT. Run it from Admin > Recon.

### Release 4.10 (SIT)

4.10.0-SNAPSHOT is in SIT, not UAT, but `main` carries it, so a local UAT or MySQL database needs the
4.10 schema (CR-2026-131, additive: new tables and nullable columns) before the app will start:
- a rebuilt database (`ops/uat/refresh-uat-db.sh`, `ops/mysql/load-mysql.sh`) already has it;
- an existing one: `db/uat/upgrade-4.10.sql` (H2, app stopped) or
  `docker exec -i cbs-mysql mysql -ucbs -pcbs cbs < db/mysql/upgrade-4.10.sql`.

Staff users `sowusu`, `nadjei`, `lbaptiste`, `cfrimpong` (password `Welcome2026`) are loaded with it.
The volume data has no 4.10 activity. The nightly dormancy job flags accounts with no customer
activity for 12 months as DORMANT; on the volume dataset that is about 1,000 accounts the first
night. Set `cbs.dormancy.flag-accounts=false` if a test needs them active.

## Rules of engagement

1. **Look before you touch.** Run read-only queries first. Write down what you expect to change
   before you change it.
2. **No ad-hoc data fixes.** In production every data change needs a change record (CR) and a second
   pair of eyes. Practise the same way. Write the script, have someone review it, then run it inside a
   transaction:
   ```sql
   SET AUTOCOMMIT OFF;
   -- your UPDATE / DELETE
   -- check the row counts match what you expected
   COMMIT;   -- or ROLLBACK;
   ```
3. **Keep a log.** Note what you ran, when, and the row counts. Your RCA timeline will need it.
4. **Take a backup before anything risky.** Stop the app, then `cp data/uat/cbs.mv.db somewhere-safe/`,
   or use `ops/uat/refresh-uat-db.sh --backup`, which copies before rebuilding. To restore, stop the
   app and copy the file back.
5. **Don't refresh casually.** A refresh takes several minutes and wipes everything, including the
   state you may need as evidence. Refresh only when you mean to start over.
6. **Schema changes go through the DBA.** If a fix needs a schema change, write the DDL for
   `db/uat/schema-h2.sql` as part of the change. Hibernate will not create it for you here.

## Batch schedule

The jobs run on their real schedules for as long as the application is up. If you leave UAT running
overnight, end of day, arrears and the other nightly jobs **will** run and change data.

| Job | When | Effect |
|---|---|---|
| Clearing | every 2 minutes | sends pending external payments and settles sent ones |
| Standing orders | 06:00 daily | executes due standing orders |
| Term-deposit maturity | 01:00 daily | pays out maturing deposits |
| Loan arrears | 02:00 daily | marks missed instalments overdue and charges late fees |
| Dormancy report | 02:30 daily | report only |
| End of day | 23:30 daily | posts the day's ledger to the GL |
| Daily reconciliation | 23:50 daily | ledger vs balances, GL movement, cards, tills; writes breaks |
| Card authorisation expiry | 01:30 daily | releases holds for authorisations not settled within 7 days |
| Monthly fees | 00:15 on the 1st | maintenance and per-item fees |
| Monthly interest | 00:05 on the 1st | savings interest for the previous month |
| Audit housekeeping | 03:00 Sundays | no-op (handled by ETL) |

Crons are in `application.properties` (`cbs.*.cron`). To stop a job while you investigate, override
its cron at start-up with `-` (disabled), e.g.
`-Dspring-boot.run.arguments=--cbs.eod.cron=-`.

## Live traffic

`ops/traffic/branch_traffic.py` replays a production-like mix of card authorisations, teller
deposits and withdrawals, transfers, the occasional large cash deposit and withdrawals that need
approval. It opens tills for `teller1` and `teller2` first, and acts as the card network's clearing
house: approved POS authorisations are settled in batches about five minutes later
(`--settle-after`), some with a tip added. Use it to investigate while the ledger is moving, as you
would in production.

```bash
python3 ops/traffic/branch_traffic.py                    # ~40 requests/min until Ctrl+C
python3 ops/traffic/branch_traffic.py --rate 150 --minutes 20 --quiet
python3 ops/traffic/branch_traffic.py --base-url http://localhost:9090
```

The first run lists every account and card through the admin APIs, which is slow on UAT. The lists
are cached in `data/uat/traffic-cache.json`. Delete that file after a refresh.

## Performance expectations

The application was never tuned for this volume. Some screens and endpoints that are instant on dev
take seconds or more on UAT. That is normal for this system. Typical timings on a developer laptop:

| Operation | Dev | UAT |
|---|---|---|
| Staff account list (`GET /api/accounts`) | instant | ~20 s |
| Teller customer search | instant | ~10 s |
| One-month statement for a busy business account | instant | ~10+ s |
| End of day over the snapshot's GL backlog (~14k rows) | seconds | ~10-15 min, one transaction |
| Daily reconciliation (`POST /api/admin/recon/run`) | ~1 s | ~50 s |
| Requesting a reversal (lookup by reference) | instant | ~15-20 s |

Plan around the last one. Start the run deliberately, and don't restart the app halfway through
unless you mean to roll it back.

Measure before and after you change anything:

```properties
# add to the command line or application-uat.properties while measuring
spring.jpa.properties.hibernate.generate_statistics=true
logging.level.org.hibernate.stat=DEBUG
```

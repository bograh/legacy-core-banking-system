# HPB Core Banking System (CBS)

Core banking back end for **Harbor Point Bank**: customers, savings and current accounts, teller
deposits and withdrawals, internal and external transfers, standing orders, loans, term deposits,
debit cards, holds, fees, interest, maker-checker approvals, AML alerts, end of day and general
ledger, statements and audit.

> Maintainers: Core Banking team (#cbs-dev). Architecture section last reviewed **2019**.
>
> Full documentation: [docs/manual](docs/manual/README.md) (architecture, business rules, data model,
> API, screens, jobs, security, configuration, operations, development).

---

## Prerequisites

- **JDK 8** (the build targets Java 8; newer JDKs are not supported for running the app)
- Maven 3.6+
- (optional) MySQL 5.7 for the `mysql` profile

## Build and run

```bash
# build and run the tests
mvn clean verify

# run locally (H2 in-memory DB, seeded from src/main/resources/data.sql)
mvn spring-boot:run

# or run the WAR
java -jar target/core-banking.war
```

The app starts on <http://localhost:8080>. If port 8080 is taken, add `--server.port=9090` (or use
`-Dspring-boot.run.arguments=--server.port=9090` with `spring-boot:run`).

- Web UI (JSP): <http://localhost:8080/login>
- H2 console: <http://localhost:8080/h2-console>, JDBC URL `jdbc:h2:mem:cbsdb`, user `sa`, no password

### MySQL profile

A local MySQL 5.7 runs in Docker. Its data is kept in the `cbs-mysql-data` volume, so it survives
application and container restarts (`docker compose down -v` deletes it).

```bash
docker compose up -d mysql                              # MySQL 5.7 on localhost:3306, user/password cbs/cbs
ops/mysql/load-mysql.sh                                 # once: schema + the UAT data (build it first with ops/uat/refresh-uat-db.sh)
ops/mysql/load-mysql.sh --source dev                    # ...or just the small dev seed
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
docker exec -it cbs-mysql mysql -ucbs -pcbs cbs         # SQL client
```

The schema (`db/mysql/schema-mysql.sql`) is the MySQL copy of `db/uat/schema-h2.sql`; Hibernate only
validates it. Re-running the loader replaces everything in the database.

### UAT profile (production-sized data)

The dev profile resets a small in-memory database on every start. UAT is a persistent H2 file
database with a production-sized, masked dataset: ~20k customers, ~30k accounts, ~1.4M ledger rows,
loans, term deposits, cards and a year of payments, including the data-quality problems found in
production (migrated mainframe records, duplicates, legacy statuses). It is **not** reset when the
application restarts.

```bash
ops/uat/refresh-uat-db.sh                              # build data/uat/cbs.mv.db (5-10 min, destructive)
mvn spring-boot:run -Dspring-boot.run.profiles=uat     # run against it
python3 ops/traffic/branch_traffic.py                  # optional: live teller and card traffic
```

Read [`docs/ops/uat-runbook.md`](docs/ops/uat-runbook.md) first. The batch jobs run on their real
schedules, and changes you make stay until the next refresh.

## Users (dev only)

| Username | Password | Roles | Notes |
|---|---|---|---|
| admin | admin123 | ADMIN, TELLER | back-office, audit, interest runs |
| teller1 / teller2 | teller123 | TELLER | deposits, withdrawals, any account |
| jdoe | password | CUSTOMER | John Doe: 1002003001 (savings), 1002003002 (current) |
| asmith | password | CUSTOMER | Alice Smith: 1002003003, 1002003008 (frozen) |
| kmensah | password | CUSTOMER | Kwame Mensah: 1002003004, 1002003007 |
| mgarcia | password | CUSTOMER | Maria Garcia: 1002003006 |
| atlasops | password | CUSTOMER | Atlas Logistics Ltd: 1002003005 (about 4,000 transactions) |
| cardnet | cardnet123 | NETWORK | card network simulator; may only call `/api/network/**` |
| sowusu | Welcome2026 | TELLER, SUPERVISOR | staff user in `STAFF_USER` (4.10); approval limit 100,000 |
| nadjei / lbaptiste | Welcome2026 | TELLER | staff users; limits 10,000 / 25,000 |
| cfrimpong | Welcome2026 | ADMIN, TELLER | staff user; MLRO, approves SARs |

Seeded extras: debit cards for jdoe (`4000123412341234`), kmensah (`4000567856785678`) and asmith
(blocked); term deposits for jdoe and asmith; a legal hold on 1002003007; two beneficiaries and a
rent standing order for jdoe; an SME loan application awaiting approval.

## API quick reference

All endpoints use HTTP Basic (or the session from the login page).

```bash
# accounts
curl -u jdoe:password localhost:8080/api/accounts
curl -u jdoe:password localhost:8080/api/accounts/1002003001
curl -u jdoe:password "localhost:8080/api/accounts/1002003001/transactions?page=0&size=20"
curl -u jdoe:password "localhost:8080/api/accounts/1002003001/statement?from=2026-10-01&to=2026-10-31"

# teller operations
curl -u teller1:teller123 -H 'Content-Type: application/json' \
     -d '{"accountNumber":"1002003001","amount":250.00,"remarks":"cash"}' localhost:8080/api/transactions/deposit
curl -u teller1:teller123 -H 'Content-Type: application/json' \
     -d '{"accountNumber":"1002003002","amount":100.00}' localhost:8080/api/transactions/withdraw

# transfer (customers: from own accounts only)
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"fromAccount":"1002003002","toAccount":"1002003001","amount":50.00}' localhost:8080/api/transactions/transfer

# loans (application goes to the approval queue; a member of staff approves it)
curl -u jdoe:password localhost:8080/api/loans/products
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"productCode":"PERSONAL","accountNumber":"1002003001","amount":5000,"termMonths":12}' localhost:8080/api/loans/apply
curl -u jdoe:password localhost:8080/api/loans/LN12345678          # includes schedule
curl -u jdoe:password -H 'Content-Type: application/json' -d '{"amount":"445.41"}' localhost:8080/api/loans/LN12345678/repay

# term deposits
curl -u jdoe:password localhost:8080/api/term-deposits/rates
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"accountNumber":"1002003001","amount":2000,"termMonths":6,"autoRenew":false}' localhost:8080/api/term-deposits
curl -u jdoe:password -X POST localhost:8080/api/term-deposits/TD10460391/break

# cards
curl -u jdoe:password localhost:8080/api/cards
curl -u teller1:teller123 -H 'Content-Type: application/json' -d '{"accountNumber":"1002003001"}' localhost:8080/api/cards
curl -u jdoe:password -X POST "localhost:8080/api/cards/4000123412341234/block?reason=lost"
curl -u cardnet:cardnet123 -H 'Content-Type: application/json' \
     -d '{"cardNumber":"4000123412341234","amount":25.00,"merchant":"CORNER GROCERY","channel":"POS"}' localhost:8080/api/network/authorize
# clearing file from the network: settles earlier authorisations (use the authCode from the response above)
curl -u cardnet:cardnet123 -H 'Content-Type: application/json' \
     -d '[{"cardNumber":"4000123412341234","authCode":"123456","amount":27.50,"merchant":"CORNER GROCERY"}]' \
     localhost:8080/api/network/settlement

# beneficiaries, external payments, standing orders
curl -u jdoe:password localhost:8080/api/beneficiaries
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"requestId":"<unique per payment; reuse it when retrying>","fromAccount":"1002003002","beneficiaryId":1,"amount":200,"reference":"Rent"}' \
     localhost:8080/api/payments/external
curl -u jdoe:password -H 'Content-Type: application/json' \
     -d '{"fromAccount":"1002003002","toAccount":"1002003001","amount":100,"dayOfMonth":31}' localhost:8080/api/standing-orders
curl -u jdoe:password -X PUT -H 'Content-Type: application/json' -d '{"nickname":"Landlord"}' localhost:8080/api/beneficiaries/1
curl -u jdoe:password -X POST localhost:8080/api/standing-orders/1/pause            # and /resume
curl -u jdoe:password -X PUT -H 'Content-Type: application/json' -d '{"amount":"120","dayOfMonth":"15"}' \
     localhost:8080/api/standing-orders/1
curl -u kmensah:password "localhost:8080/api/loans/LN20261107/payoff-quote?date=2026-12-01"
curl -u kmensah:password -X POST -H 'Content-Type: application/json' -d '{}' localhost:8080/api/loans/LN20261107/payoff
curl -u jdoe:password -X POST localhost:8080/api/term-deposits/TD10460391/break                 # approval (202)

# staff
curl -u teller1:teller123 localhost:8080/api/customers
curl -u teller1:teller123 -H 'Content-Type: application/json' \
     -d '{"accountNumber":"1002003001","amount":"750","holdType":"LEGAL","reason":"Court order"}' localhost:8080/api/holds
curl -u teller1:teller123 localhost:8080/api/approvals
curl -u teller1:teller123 -H 'Content-Type: application/json' \
     -d '{"reference":"TXN0123456789ABCDEF","reason":"Keyed to the wrong account"}' localhost:8080/api/transactions/reversals
curl -u teller1:teller123 -X POST "localhost:8080/api/tills/open?tillCode=101-T01&openingCash=5000"
curl -u teller1:teller123 localhost:8080/api/tills/mine
curl -u teller1:teller123 -X POST "localhost:8080/api/tills/close?declaredCash=5000"
curl -u teller2:teller123 -X POST localhost:8080/api/approvals/1/approve
curl -u teller1:teller123 -H 'Content-Type: application/json' -d '{"limit":"1500"}' localhost:8080/api/accounts/1002003002/overdraft
curl -u teller1:teller123 -X POST "localhost:8080/api/accounts/1002003006/freeze?reason=Fraud%20check"
curl -u teller1:teller123 -X POST "localhost:8080/api/accounts/1002003006/unfreeze?reason=ID%20verified"     # approval
curl -u teller1:teller123 -X POST "localhost:8080/api/accounts/1002003006/close?reason=Customer%20request"    # approval
curl -u teller1:teller123 -X PUT -H 'Content-Type: application/json' -d '{"dailyLimit":"2500"}' \
     localhost:8080/api/cards/4000123412341234/limit                                                         # increase: approval
curl -u admin:admin123 localhost:8080/api/admin/audit
curl -u admin:admin123 -X POST localhost:8080/api/admin/interest/run
curl -u admin:admin123 -X POST localhost:8080/api/admin/eod/run
curl -u admin:admin123 localhost:8080/api/admin/gl/trial-balance
curl -u admin:admin123 localhost:8080/api/admin/gl/reconciliation
curl -u admin:admin123 localhost:8080/api/admin/aml/alerts
curl -u admin:admin123 -X POST localhost:8080/api/admin/recon/run
curl -u admin:admin123 localhost:8080/api/admin/recon/breaks
curl -u admin:admin123 localhost:8080/api/admin/calendar?year=2026
```

### Web screens

| Path | Who | What |
|---|---|---|
| `/dashboard` | everyone | accounts; for customers also loans, term deposits and cards |
| `/teller` | TELLER, ADMIN | cash deposit, withdrawal, transfer, reversal forms; find an account |
| `/teller/customers` | TELLER, ADMIN | customer search and onboarding (KYC goes to the approval queue) |
| `/teller/customers/{id}` | TELLER, ADMIN | customer details, KYC, accounts, cards, loans, term deposits; open an account |
| `/teller/accounts/{number}` | TELLER, ADMIN | account servicing: freeze/unfreeze, closure, overdraft, holds, cards |
| `/teller/approvals` | TELLER, ADMIN | maker-checker queue |
| `/teller/till` | TELLER, ADMIN | open, balance and close your till; all tills today (ADMIN) |
| `/admin/audit` | ADMIN | audit log and interest runs |
| `/admin/aml` | ADMIN | AML alert review |
| `/admin/eod` | ADMIN | run end of day, reconciliation, trial balance |
| `/admin/recon` | ADMIN | daily reconciliation runs and open breaks |
| `/admin/aml/cases` | ADMIN | AML cases: investigation notes, closure, SAR requests |
| `/admin/staff` | ADMIN | staff users: roles, approval limits, lock/unlock, password reset |
| `/admin/reports` | ADMIN | trial balance, liquidity, loan arrears ageing, dormant balances (CSV) |
| `/teller/loans`, `/teller/loans/{n}` | TELLER, ADMIN | loan list, schedule, repayment, payoff quote |
| `/teller/cheques` | TELLER, ADMIN | pay in cheques, returns; clearing run (ADMIN) |
| `/payments`, `/payees` | CUSTOMER | pay a payee, payment history, manage payees |
| `/standing-orders` | CUSTOMER | set up, change, pause, resume, cancel standing orders |
| `/cards` | CUSTOMER | freeze/unfreeze, lost or stolen, online purchases, travel notice |
| `/loans`, `/loans/{n}` | CUSTOMER | repayments preview, apply, repay, pay off early |
| `/deposits` | CUSTOMER | open, maturity instruction, ask to break early |
| `/bulk-payments` | CUSTOMER (staff: view) | upload a CSV of payments, track and retry files |
| `/messages` | CUSTOMER | alerts inbox and alert settings |
| `/accounts/{n}/statement/download` | owner, staff | statement as CSV or printable page (`format=csv|print`) |

## Business rules (summary)

- **Approvals:** a second member of staff (maker-checker) must approve: cash withdrawals and external
  payments of 5,000.00 or more, overdraft limit changes, loan applications, reversals, KYC verification
  of new customers, unfreezing or closing an account, releasing a legal hold and card limit increases.
  Since 4.10 also: breaking a term deposit early, reactivating a dormant account, bulk payment files
  and SAR filing (ADMIN only). Freezing an account, placing a hold, blocking a card and lowering a card
  limit take effect at once.
- **Approval limits (4.10):** the approver's limit must cover the request amount: teller 10,000.00,
  supervisor 100,000.00, admin no limit; can be set per staff user.
- **Staff users (4.10):** temporary password on creation or reset, changed at first login; 5 wrong
  passwords lock the account.
- **Reversals:** deposits, withdrawals, transfers (both legs) and fees from the last 30 days. Contra
  entries are posted with the original's value date; nothing is edited or deleted.
- **Business days and value dates:** weekends and the bank holidays in `BANK_HOLIDAY` are not business
  days. Branch entries after 17:00 and external payments after 15:30 (bank time, America/New_York),
  or on a non-business day, are value-dated the next business day. Payments are sent on their value date.
- **Holds:** active holds reduce the available balance. Manual (branch) holds can be released by the
  branch; legal holds need approval; card holds are released by settlement or expiry.
- **Accounts:** an account can only be closed with a zero balance and no legal or manual holds. On
  closure its cards are blocked.
- **KYC:** new customers start PENDING; accounts can only be opened for VERIFIED customers.
- **Fees:** overdraft fee 35.00 per withdrawal into overdraft. Monthly maintenance fee 5.00 on current
  accounts below 1,000.00, plus 0.50 per customer transaction above 20 a month. External payment fee 1.50.
- **Term deposits:** 3/6/12/24 months at 3.00/3.75/4.50/5.00%. Minimum 1,000.00. Breaking early pays
  interest at the contract rate minus 1%.
- **Loans:** annuity repayment schedule, first instalment one month after disbursement. The product
  late fee is charged once per missed instalment.
- **Cards:** daily limit (default 1,000.00) across POS and ATM. Expiry printed as MM/yy. A POS approval
  places a CARD hold; the account is debited when the network's settlement record arrives. Unsettled
  authorisations expire after 7 days. ATM withdrawals are debited immediately.
- **Tills:** branch cash is recorded against the teller's open till. Variances at close are journalled
  to GL 5900. Not enforced yet (`cbs.tills.enforce=false`).
- **Large payments:** external payments of 5,000.00 or more are HELD (nothing debited) until approved,
  then continue as below; rejected ones end as REJECTED. Standing orders are not held.
- **Clearing simulator:** external payments go PENDING, then SENT on their value date, then SETTLED
  about 2 minutes later. Payments to account numbers ending in `000` come back as RETURNED (R02), and so
  do payments whose settlement date is not a banking day; the amount is refunded, the fee is not.
- **AML:** alert on any single cash transaction of 10,000.00 or more, and on 3 or more cash deposits
  totalling 10,000.00 or more within 24 hours. Alerts can be escalated into a case per account;
  a SAR needs MLRO (ADMIN) approval.
- **New payees (4.10):** payments of more than 500.00 to a payee are refused for 24 hours after it is
  added. Payees added before 4.10 are not affected.
- **Statements (4.10):** downloads cover whole days in bank time with an opening balance; up to a year.
- **Loan payoff (4.10):** instalments due + principal not yet due + interest since the last
  instalment date + 1% early repayment fee (none when 3 or fewer instalments remain).
- **Cheques (4.10):** credited when paid in, held until the funds-available date (3 days). Returned
  cheques are debited with a 15.00 fee. Simulator: cheques drawn on accounts ending `000` are returned
  on the third business day.
- **Bulk payments (4.10):** CSV up to 500 lines, approved as a whole, paid line by line; stops at the
  first line that fails and can be retried. 0.50 per external line.
- **Fee arrears (4.10):** fees the account cannot cover are recorded and collected from later credits.
- **Dormancy (4.10):** no branch or online activity for 12 months makes an active account DORMANT;
  reactivation needs ID and approval. Dormant 5 years with a balance: reported as unclaimed.
- **Cards (4.10):** cardholders can freeze/unfreeze (not bank blocks), report lost (replacement with
  the same limit) and switch online (ECOM) purchases off.

## Batch jobs

| Job | Default schedule | Property |
|---|---|---|
| Month-end interest | 00:05 on the 1st | `cbs.interest.cron` |
| Monthly fees | 00:15 on the 1st | `cbs.fees.cron` |
| Term deposit maturity | 01:00 daily | `cbs.td.maturity.cron` |
| Loan arrears | 02:00 daily | `cbs.loans.arrears.cron` |
| Dormancy (flags DORMANT) | 02:30 daily | `cbs.dormancy.cron`, `cbs.dormancy.flag-accounts` |
| Fee arrears collection | every 30 minutes | `cbs.fees.arrears.cron` |
| Cheque clearing | 07:00 daily | `cbs.cheques.cron` |
| Bulk payments | every 2 minutes | `cbs.bulk.cron` |
| Customer alerts | every minute | `cbs.alerts.cron` |
| Standing orders | 06:00 daily | `cbs.standing-orders.cron` |
| Clearing simulator | every 2 minutes | `cbs.clearing.cron` |
| End of day / GL | 23:30 daily | `cbs.eod.cron` |
| Daily reconciliation | 23:50 daily | `cbs.recon.cron` |
| Card authorisation expiry | 01:30 daily | `cbs.cards.auth-expiry.cron` |
| Audit housekeeping | 03:00 Sundays | `cbs.audit.housekeeping.cron` |

Override any of them for local testing, for example
`java -jar target/core-banking.war "--cbs.td.maturity.cron=*/30 * * * * ?"`.

## Architecture overview

*(Last updated March 2019. Some details may be out of date.)*

```
 Browser (JSP)      Branch teller app / partners (REST)
       |                       |
       v                       v
 +-------------------------------------------------+
 |  controller/   WebController (JSP), *RestController, Admin |
 |  service/      AccountService, TransactionService,          |
 |                TransferService, InterestService,            |
 |                StatementService, AuditService               |
 |  dao/ + repository/   Spring Data JPA repositories          |
 |  entity/       JPA entities                                 |
 +-------------------------------------------------+
                         |
                     Oracle 11g (prod) / H2 (dev)
```

- **Layers:** controller, service, dao, entity. DTOs live in `dto/`. Static helpers are in `util/`.
- **Transactions:** service methods are transactional. Each money movement writes a ledger entry
  (`ACCT_TXN`) and an audit record (`AUDIT_LOG`, written in its own transaction).
- **Batch:** month-end interest is posted by a **Quartz** job defined in `quartz-jobs.xml`
  (runs 00:05 on the 1st). Each period is posted once (tracked in `INTEREST_RUN`).
- **Statements:** generated on demand as PDF (iText) and emailed to the customer.
- **Security:** Spring Security with roles CUSTOMER, TELLER and ADMIN. `/api/admin/**` is restricted
  to ADMIN. Customers can only see their own accounts.
- **Fees:** overdraft fee of $35 each time a withdrawal takes a current account below zero (see
  `FeeSchedule` in `legacy-context.xml`).
- **Interest:** simple daily accrual (actual/365) on the closing balance, posted monthly to savings
  accounts.
- **Integration:** nightly mainframe sync over MQ (`CBS.MF.SYNC.Q`).

## Project layout

```
src/main/java/com/hpb/cbs
  batch/        scheduled jobs
  config/       security and MVC config
  controller/   REST and JSP controllers
  dao/          Spring Data repositories (older)
  repository/   Spring Data repositories (newer)
  dto/          request and response objects
  entity/       JPA entities
  exception/
  service/
  util/  utils/ static helpers
src/main/resources
  application.properties, application-mysql.properties, application-uat.properties
  legacy-context.xml   remaining XML bean definitions
  data.sql             H2 seed data
src/main/webapp/WEB-INF/jsp   JSP views
db/
  mysql/               MySQL schema (DBA-owned)
  uat/                 UAT schema (DBA-owned) and volume dataset
ops/
  uat/                 UAT database refresh
  mysql/               load the MySQL database from the UAT or dev data
  traffic/             synthetic branch / card traffic for UAT
docs/
  issues/              open production tickets
  ops/                 runbooks
  rca-template.md
  migration-roadmap.md
```

## Known issues

See [`docs/issues/`](docs/issues/README.md). Use [`docs/rca-template.md`](docs/rca-template.md) for
write-ups.

## Answer key

Encrypted answers for the open issues are in `answer-key/` (see `answer-key/README.md`). Only open
it once you've finished your investigation.

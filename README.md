# HPB Core Banking System (CBS)

Core banking back end for **Harbor Point Bank**: customers, savings and current accounts, teller
deposits and withdrawals, internal transfers, monthly interest, overdraft fees, statements and audit.

> Maintainers: Core Banking team (#cbs-dev). Architecture section last reviewed **2019**.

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

```bash
mysql -u root -p -e "CREATE DATABASE cbs; CREATE USER 'cbs'@'%' IDENTIFIED BY 'cbs'; GRANT ALL ON cbs.* TO 'cbs'@'%';"
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
mysql -u cbs -p cbs < db/mysql/seed-mysql.sql
```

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

# staff
curl -u teller1:teller123 localhost:8080/api/customers
curl -u admin:admin123 localhost:8080/api/admin/audit
curl -u admin:admin123 -X POST localhost:8080/api/admin/interest/run
```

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
  application.properties, application-mysql.properties
  legacy-context.xml   remaining XML bean definitions
  data.sql             H2 seed data
src/main/webapp/WEB-INF/jsp   JSP views
```

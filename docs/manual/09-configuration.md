# 9. Configuration

Configuration is Spring Boot properties in `src/main/resources/application.properties`, overridden per
profile by `application-<profile>.properties`, and on the command line
(`--cbs.dormancy.flag-accounts=false`) or environment (`CBS_DORMANCY_FLAG_ACCOUNTS=false`). A few values
are code constants or XML beans; they are listed at the end.

## Profiles

| Profile | File | Database | Schema | Data |
|---|---|---|---|---|
| *(default, dev)* | `application.properties` | H2 in memory `jdbc:h2:mem:cbsdb` | created by Hibernate (`create-drop`) | `data.sql` on every start |
| `uat` | `application-uat.properties` | H2 file `./data/uat/cbs` (`AUTO_SERVER=TRUE`) | `validate` against `db/uat/schema-h2.sql` | built once by `ops/uat/refresh-uat-db.sh` |
| `mysql` | `application-mysql.properties` | MySQL 5.7 `localhost:3306/cbs` (user `cbs`/`cbs`) | `validate` against `db/mysql/schema-mysql.sql` | loaded once by `ops/mysql/load-mysql.sh` |

Activate with `--spring.profiles.active=mysql` or `-Dspring-boot.run.profiles=mysql` (Maven).

## Application properties

### Server, database and JPA

| Property | Default | Meaning |
|---|---|---|
| `server.port` | 8080 | HTTP port |
| `server.servlet.session.timeout` | 15m | web session timeout |
| `cbs.bank.name` | Harbor Point Bank | name in page headers and statements |
| `spring.datasource.*` | H2 in memory | per profile, see above |
| `spring.datasource.initialization-mode` | embedded | runs `data.sql` on the dev database only |
| `spring.h2.console.enabled` / `.path` | true / `/h2-console` | H2 web console (off in `mysql`) |
| `spring.jpa.hibernate.ddl-auto` | create-drop | `validate` in `uat` and `mysql` |
| `spring.jpa.show-sql` | false | log SQL |
| `spring.jpa.properties.hibernate.jdbc.time_zone` | UTC | JDBC time zone for timestamps |
| `spring.mvc.view.prefix` / `.suffix` | `/WEB-INF/jsp/` / `.jsp` | JSP location |
| `spring.jackson.serialization.write-dates-as-timestamps` | false | ISO dates in JSON |
| `spring.jackson.date-format` | `yyyy-MM-dd'T'HH:mm:ss` | JSON date format |

### Scheduling

| Property | Default | Job |
|---|---|---|
| `spring.task.scheduling.pool.size` | 4 | job threads |
| `spring.task.scheduling.thread-name-prefix` | `cbs-job-` | thread names |
| `cbs.interest.cron` | `0 5 0 1 * ?` | month-end interest |
| `cbs.fees.cron` | `0 15 0 1 * ?` | monthly fees |
| `cbs.td.maturity.cron` | `0 0 1 * * ?` | term deposit maturity |
| `cbs.cards.auth-expiry.cron` | `0 30 1 * * ?` | card authorisation expiry |
| `cbs.loans.arrears.cron` | `0 0 2 * * ?` | loan arrears |
| `cbs.dormancy.cron` | `0 30 2 * * ?` | dormancy |
| `cbs.audit.housekeeping.cron` | `0 0 3 * * SUN` | audit housekeeping |
| `cbs.standing-orders.cron` | `0 0 6 * * ?` | standing orders |
| `cbs.cheques.cron` | `0 0 7 * * ?` | cheque clearing |
| `cbs.clearing.cron` | `0 */2 * * * ?` | payments clearing simulator |
| `cbs.bulk.cron` | `30 */2 * * * ?` | bulk payments |
| `cbs.alerts.cron` | `15 * * * * ?` | customer alerts |
| `cbs.fees.arrears.cron` | `0 */30 * * * ?` | fee arrears collection |
| `cbs.eod.cron` | `0 30 23 * * ?` | end of day |
| `cbs.recon.cron` | `0 50 23 * * ?` | reconciliation |

Spring cron format: second, minute, hour, day of month, month, day of week.

### Business settings

| Property | Default | Meaning |
|---|---|---|
| `cbs.bank.zone` | America/New_York | bank time zone for business days, cut-offs, statement days |
| `cbs.cutoff.branch` | 17:00 | branch entries after this are value-dated the next business day |
| `cbs.cutoff.payments` | 15:30 | external payments after this go the next business day |
| `cbs.cards.auth-hold-days` | 7 | days a POS authorisation holds funds before it expires |
| `cbs.tills.enforce` | false | require an open till for branch cash |
| `cbs.tills.variance-alert` | 100.00 | flag till variances above this |
| `cbs.cheques.clearing-days` | 3 | days an uncleared cheque is held |
| `cbs.dormancy.months` | 12 | months without customer activity before an account is dormant |
| `cbs.dormancy.flag-accounts` | true | false: the dormancy job only reports |

Commented out and unused: `cbs.mail.*` (email switched off in 2020), `cbs.mainframe.*` (decommissioned).

## Values in code

`com.hpb.cbs.util.Constants` (a TODO to move them to configuration is CBS-1102):

| Constant | Value |
|---|---|
| `DEFAULT_CURRENCY` | USD |
| `OVERDRAFT_FEE` | 35.00 |
| `MIN_OPENING_BALANCE_SAVINGS` | 100.00 |
| `MAX_SINGLE_WITHDRAWAL` | 10,000.00 |
| `DAYS_IN_YEAR` | 365 |
| `TD_MINIMUM`, `TD_EARLY_BREAK_PENALTY_RATE` | 1,000.00, 1% |
| `LOAN_EARLY_REPAYMENT_FEE_RATE`, `..._FEE_FREE_MONTHS` | 1%, 3 |
| `APPROVAL_THRESHOLD` | 5,000.00 (large withdrawals and payments) |
| `LARGE_CASH_THRESHOLD` | 10,000.00 (AML) |
| `EXTERNAL_PAYMENT_FEE` | 1.50 |
| `PAYEE_COOLING_OFF_HOURS`, `NEW_PAYEE_LIMIT` | 24, 500.00 |
| `BULK_PAYMENT_FEE`, `BULK_MAX_LINES` | 0.50, 500 |
| `SYSTEM_USER` | system |

Elsewhere in code:

| Where | Value |
|---|---|
| `TermDepositService.RATE_CARD` | 3 m 3.00%, 6 m 3.75%, 12 m 4.50%, 24 m 5.00% |
| `StaffDirectory.ROLE_LIMITS` | TELLER 10,000.00, SUPERVISOR 100,000.00, ADMIN none |
| `StaffDirectory.MAX_FAILED_LOGINS` | 5 |
| `ChequeService.RETURNED_CHEQUE_FEE` | 15.00 |
| `ReversalService.MAX_AGE_DAYS` | 30 |
| `StatementExportService.MAX_DAYS` | 366 |
| `ReportService.ESCHEAT_YEARS` | 5 |
| `NotificationPreference` defaults | large debit 1,000.00, low balance 100.00, email on, SMS off |
| `PaymentService.HPB_ROUTING` | 011000015 |
| `CardService` default daily limit | 1,000.00 (maximum 5,000.00) |

## XML beans (`legacy-context.xml`)

| Bean | Settings |
|---|---|
| `feeSchedule` (`FeeSchedule`) | `overdraftFee` 35.00, `monthlyMaintenanceFee` 5.00, `freeTransactionsPerMonth` 20 |
| `monthEndInterestJob` (`InterestScheduler`) | the interest job |

The statement mailer and mainframe sync beans are commented out.

## Logging (`log4j2.xml`)

- Console and `logs/cbs.log`, rolled daily to `logs/cbs-yyyy-MM-dd.log.gz`, 14 kept.
- `com.hpb.cbs` at INFO; Spring and Hibernate SQL at WARN. Uncomment the `BasicBinder` logger to see SQL
  parameter values.

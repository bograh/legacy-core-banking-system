# 10. Operations

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 8 | e.g. `export JAVA_HOME=~/.jdks/jdk8u512-b09`; newer JDKs are not supported by this stack |
| Maven | 3.6+ | no wrapper in the repository; `-o` (offline) works once dependencies are cached |
| Docker | with Compose | only for the MySQL profile |
| Python | 3.6+ | only for the traffic generator |

## Build

```bash
mvn clean verify                 # compile, run the tests (about 170), build target/core-banking.war
mvn -DskipTests package          # WAR only
```

## Run

```bash
mvn spring-boot:run                                         # dev: H2 in memory, data.sql
java -jar target/core-banking.war                           # same, from the WAR
java -jar target/core-banking.war --server.port=9090        # another port
mvn spring-boot:run -Dspring-boot.run.profiles=uat          # UAT H2 file database
java -jar target/core-banking.war --spring.profiles.active=mysql
```

Started when the log shows `Started CoreBankingApplication`. Then open <http://localhost:8080/login>.
The WAR can also be deployed to an external Tomcat 9 (`SpringBootServletInitializer`).

Only run **one instance per database**: the scheduled jobs have no cluster lock.

## Databases

### Dev (H2 in memory)

Created from the entities and filled from `data.sql` on every start; everything is lost on stop.
Console: <http://localhost:8080/h2-console>, URL `jdbc:h2:mem:cbsdb`, user `sa`, no password.

### UAT (H2 file)

See the [UAT runbook](../ops/uat-runbook.md) for the dataset and the rules of engagement.

```bash
ops/uat/refresh-uat-db.sh [--backup]     # rebuilds data/uat/cbs.mv.db: schema-h2.sql + data.sql + volume data
mvn spring-boot:run -Dspring-boot.run.profiles=uat
```

The database file is about 300 MB and the rebuild takes several minutes. `AUTO_SERVER=TRUE` lets a SQL
client share it with the running application.

### MySQL (Docker)

```bash
docker compose up -d mysql                         # MySQL 5.7 on localhost:3306, cbs/cbs, volume cbs-mysql-data
ops/mysql/load-mysql.sh [--source uat|dev] [--yes] # once: schema-mysql.sql, then copy the data from H2
java -jar target/core-banking.war --spring.profiles.active=mysql
```

- `--source uat` (default) copies `data/uat/cbs.mv.db` (build it first); about 4 minutes.
  `--source dev` copies the `data.sql` seed in seconds.
- The script **replaces everything** in the `cbs` database and asks you to type `LOAD` unless `--yes`.
- Data survives application and container restarts; `docker compose down -v` deletes the volume.
- The server runs with `lower_case_table_names=1`, utf8mb4 and settings tuned for bulk loads (see
  `docker-compose.yml`); these are for local use, not production durability.
- If `docker pull` fails on a credential helper, run with an empty Docker config:
  `DOCKER_CONFIG=$(mktemp -d) docker compose up -d mysql`.

### Schema upgrades

The schema is changed only through DBA change requests, recorded as sections at the end of
`db/mysql/schema-mysql.sql` and `db/uat/schema-h2.sql`. A database built from scratch has every change.
To upgrade an existing database in place (application stopped):

| Release | MySQL | UAT H2 |
|---|---|---|
| 4.10 (CR-2026-131) | `docker exec -i cbs-mysql mysql -ucbs -pcbs cbs < db/mysql/upgrade-4.10.sql` | run `db/uat/upgrade-4.10.sql` in the H2 Shell or DBeaver against `data/uat/cbs` |

The 4.10 changes are additive (new tables, nullable columns, indexes, seed staff users). If the
application stops at start-up with `Schema-validation: missing table [...]` or `missing column`, the
database needs the upgrade.

## Traffic generator

```bash
python3 ops/traffic/branch_traffic.py                       # ~40 requests/minute until Ctrl+C
python3 ops/traffic/branch_traffic.py --rate 120 --minutes 30
python3 ops/traffic/branch_traffic.py --dry-run
```

Simulates tellers (deposits, withdrawals, transfers, tills) and the card network (authorisations, then
settlement files a few minutes later) against a running instance. It caches the account and card lists
in `data/uat/traffic-cache.json`; delete it after a database refresh.

## Logs and monitoring

- Console and `logs/cbs.log` (rolled daily, 14 days kept). Job runs log a line each (`Monthly fees for
  ...`, `Cheque clearing for ...`, `Bulk batch ... stopped at line ...`, `Customer alerts: n sent`).
- Business events are in `AUDIT_LOG` (`/admin/audit`).
- Health of the books: `/admin/recon` (open breaks), `/admin/eod` (unposted rows, trial balance).
- There is no metrics or health endpoint (Actuator is not included).

## Daily checks (back office)

1. `/admin/recon`: last night's run, open breaks by check type.
2. `/admin/eod`: last run succeeded; trial balance balanced; no unposted rows from earlier days.
3. `/teller/approvals`: old pending requests.
4. `/admin/aml`: open alerts; `/admin/aml/cases`: cases waiting.
5. `/teller/cheques`: returns applied this morning.
6. `/bulk-payments`: files stuck `FAILED` or `PROCESSING`.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| **403** after submitting a form | the CSRF token belongs to an older session (another login in another tab, or the session expired while the page was open). Reload the page and resubmit. |
| **401** from the API | missing or wrong HTTP Basic credentials |
| Start-up fails with `Schema-validation` | the UAT or MySQL database is older than the code: apply the upgrade script |
| Port 8080 in use | `--server.port=9090`, or stop the other process |
| `Communications link failure` (mysql profile) | MySQL isn't running: `docker compose up -d mysql` and wait ~20 s on first start |
| Staff user cannot log in | locked after 5 wrong passwords, or disabled: unlock or reset at `/admin/staff` |
| Staff user is sent to "Change your password" | they have a temporary password; they must set their own |
| A payment to a payee is refused "New payee" | the payee was added less than 24 hours ago and the payment is over 500.00 |
| A bulk file shows `FAILED` | open it to see the line and reason; fix (usually funds) and press Retry |
| Accounts suddenly `DORMANT` after a data copy | the nightly dormancy job; reactivate through approval, or run with `cbs.dormancy.flag-accounts=false` |
| Slow pages on the UAT dataset | listing endpoints and some screens are not paged; see the UAT runbook |

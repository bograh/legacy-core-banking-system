# 11. Development guide

## Repository layout

```
├── pom.xml                         Maven build (WAR), Spring Boot 2.3.12 parent
├── docker-compose.yml              local MySQL 5.7
├── README.md, CHANGELOG.md
├── src/main/java/com/hpb/cbs/      application code (packages in Architecture)
├── src/main/resources/
│   ├── application*.properties     configuration and profiles
│   ├── data.sql                    dev seed data
│   ├── legacy-context.xml          XML beans (fee schedule, interest job)
│   ├── log4j2.xml                  logging
│   └── static/css/cbs.css          the stylesheet
├── src/main/webapp/WEB-INF/jsp/    JSP views: banking/, teller/, admin/, common/
├── src/test/java/com/hpb/cbs/      tests: controller/, service/, util/
├── db/mysql/                       MySQL schema and upgrade scripts (DBA owned)
├── db/uat/                         H2 schema, volume data, upgrade scripts (DBA owned)
├── ops/mysql/                      MySQL loader (load-mysql.sh, H2ToMySql.java)
├── ops/uat/                        UAT database refresh
├── ops/traffic/                    traffic generator
├── docs/manual/                    this manual
├── docs/ops/                       runbooks
├── docs/issues/                    tickets
└── answer-key/                     training material (encoded; see its README)
```

## Conventions

- **Java 8** syntax only (no `var`, no records); the codebase also still uses anonymous classes and
  `java.util.Date` alongside `java.time`.
- **Field injection** with `@Autowired`, as everywhere else in the codebase.
- **Money** is `BigDecimal` with scale 2 and `RoundingMode.HALF_UP`, except legacy paths that take
  `double` (`TransactionRequest.amount`, `MoneyUtil.toMoney`).
- **Business rule violations** throw `BankingException` with a message fit for the user. Controllers
  show it as a flash error (pages) or return 400 (API).
- **Every money movement** goes through a service that updates `ACCOUNT.BALANCE` and writes an
  `ACCT_TXN` row via `LedgerUtil.newEntry`, inside a `@Transactional` method. Never update balances with
  SQL.
- **Audit** significant actions with `AuditService.log(action, entityType, entityId, details)`.
- **New transaction types** need a GL posting rule in `GeneralLedgerService.RULES`, and credits need
  adding to the reconciliation ledger query in `ReconciliationService`.
- **JSON responses** are built with `dto/Views` maps or DTOs; avoid serialising entities with lazy
  associations.
- **JSP:** escape user-supplied text with `<c:out>`; include `common/header.jspf` and
  `common/messages.jspf`; every form posts `_csrf`.
- **Schema changes** need a DBA change request: add a section to both `db/mysql/schema-mysql.sql` and
  `db/uat/schema-h2.sql`, and an upgrade script for existing databases. Dev uses Hibernate's generated
  schema, so a missing CR only shows up in UAT, MySQL or production (`ddl-auto=validate`).
- **Javadoc** on new classes: what the class is for, the ticket (`CBS-nnnn`), `@author` and `@since`.

## Adding a maker-checker operation

1. Add a `TYPE_...` constant to `ApprovalRequest` (at most 20 characters).
2. In the service that owns the operation, replace the direct action with
   `approvalService.submit(type, accountNumber, amount, payload, summary)`. Put everything needed to
   execute it in the payload (it is stored as JSON). Pass the money amount so approval limits apply.
3. In `ApprovalService.execute`, dispatch the type to the method that performs it; add a branch in
   `reject` if rejection needs a follow-up.
4. Re-check state when executing (the world may have changed since the request).
5. Make every entry point (REST, pages) go through the request; don't leave an old direct endpoint.
6. Add tests: request leaves state unchanged; approval by another user executes; rejection; the maker
   cannot approve.

## Testing

```bash
mvn test                                   # all tests (about 170, a few minutes)
mvn test -Dtest=BulkPaymentServiceTest     # one class
mvn -o test                                # offline once dependencies are cached
```

- Tests are JUnit 4 with `@RunWith(SpringRunner.class)` and `@SpringBootTest`, against the dev H2
  database and `data.sql`. Most are `@Transactional`, so each test rolls back.
- The current user comes from `@WithMockUser(username = ..., roles = ...)`; switch users within a test by
  setting a `UsernamePasswordAuthenticationToken` in the `SecurityContextHolder` (see the `loginAs`
  helpers), for example to approve as a second teller.
- Seed accounts used by tests: 1002003001-1002003008 (see the Users table in Security), card
  4000123412341234 (jdoe, active), loan LN20261107 (applied), term deposits TD10458812 and TD10460391.
- Code that commits per item (bulk payments, standing orders) runs inside the test transaction in tests,
  so partial-commit behaviour is only visible in a running application.
- Test classes: `controller/` (MockMvc: accounts, admin), `service/` (one per service or feature),
  `util/` (pure functions).

## Debugging tips

- H2 console at `/h2-console` while the app runs (dev: `jdbc:h2:mem:cbsdb`).
- `spring.jpa.show-sql=true` and the `BasicBinder` logger in `log4j2.xml` for SQL with parameters.
- Shorten a job's cron on the command line to run it now, or switch it off with a far-future cron.
- The approval queue (`/teller/approvals`, `/api/approvals/recent`) and the audit log show what happened
  to a request.

## Branching and releases

- `main` is the integration branch. Each release has a `release/x.y` branch cut from it.
- Features are developed on `feature/CBS-nnnn-short-name` branches and merged into the release branch
  through pull requests (`Merge pull request #nnn from hpb/feature/...`), reviewed by another developer.
- Jenkins (maven-release-plugin) makes the release commits: `prepare release core-banking-x.y.z` (sets the
  version and tags `vx.y.z`) and `prepare for next development iteration`.
- The release branch is deployed to SIT, then UAT for business testing, then production; it is merged
  back to `main` (`Merge branch 'release/x.y'`).
- `CHANGELOG.md` gets an entry per release; `README.md` and this manual are updated with the feature.
- Hot fixes go on the release branch and are merged back.

| Branch | State |
|---|---|
| `release/4.8` | 4.8.0, production |
| `release/4.9` | 4.9.0, UAT (business testing; go-live planned 2026-11-30) |
| `release/4.10` | 4.10.0-SNAPSHOT, SIT |
| `main` | carries 4.10 |

## Tickets and RCAs

Tickets raised against production, UAT and SIT are exported to `docs/issues/` (index in its README). When
you close one, write the root-cause analysis with [docs/rca-template.md](../rca-template.md): symptom,
impact (the UAT dataset is production-shaped; see the runbook for useful queries), root cause with file
and line, fix, tests and prevention.

## Team

| Developer | Areas |
|---|---|
| Joy Okafor | approvals, fees, AML, dormancy, staff users |
| Sofia Alvarez | payments, standing orders, KYC, bulk payments, EOD |
| Daniel Lee | cards, card settlement, statements, AML cases, alerts |
| Rahul Kumar | accounts, holds, tills, account servicing, cheques |
| Mark Thompson | loans, transfers, term deposit servicing, reports |

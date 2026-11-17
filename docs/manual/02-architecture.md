# 2. Architecture

## Technology stack

| Concern | Technology |
|---|---|
| Language | Java 8 |
| Framework | Spring Boot 2.3.12 (Spring Framework 5.2, Spring Security 5.3, Spring Data JPA) |
| Persistence | Hibernate 5.4; H2 1.4.200 (dev and UAT), MySQL 5.7 (production, local `mysql` profile) |
| Web | Spring MVC: REST controllers (JSON via Jackson) and JSP views (JSTL) on embedded Tomcat 9 |
| Packaging | WAR (`target/core-banking.war`), runnable with `java -jar` or deployable to Tomcat |
| Scheduling | Spring `@Scheduled` jobs in the application process |
| Logging | Log4j2 2.17 through SLF4J and the log4j 1.2 bridge (`log4j2.xml`) |
| Build | Maven (no wrapper) |
| Tests | JUnit 4 with `SpringRunner`, `@SpringBootTest` on in-memory H2, Spring Security Test, Mockito |

`CoreBankingApplication` is the entry point. It enables scheduling, imports `legacy-context.xml`
(XML beans kept from the 2016 WebSphere deployment: the `FeeSchedule` and the month-end interest job)
and extends `SpringBootServletInitializer` so the WAR can also run in an external Tomcat.

## System context

```mermaid
flowchart LR
    C[Customers<br/>browser / mobile app] -->|JSP pages, REST| CBS
    S[Branch and back-office staff<br/>browser] -->|JSP pages, REST| CBS
    P[Partners / support tools] -->|REST, HTTP Basic| CBS
    N[Card network] -->|/api/network| CBS
    CBS[(CBS<br/>Spring Boot WAR)] --> DB[(H2 / MySQL)]
    CBS -. simulated .-> CH[Clearing house<br/>payments and cheques]
    CBS -. stub, logs only .-> NG[Notification gateway<br/>email / SMS]
    NM[Notification microservice] -. reads .-> DB
```

There are no live outbound integrations. The clearing house (external payments, cheque returns) is
simulated inside CBS by scheduled jobs; the notification gateway is a stub that logs; the mainframe
sync and statement mailer beans are commented out in `legacy-context.xml`. Historically a separate
notification microservice read the audit table.

## Layers

```mermaid
flowchart TB
    subgraph Web
      RC[REST controllers<br/>controller/*Controller]
      WC[Web controllers<br/>controller/*WebController, TellerController...]
      JSP[JSP views<br/>WEB-INF/jsp]
    end
    subgraph Domain
      SV[Services<br/>service/*]
      UT[Utilities<br/>util/*, utils/SecurityUtils]
      JB[Batch jobs<br/>batch/*]
    end
    subgraph Persistence
      DAO[Spring Data repositories<br/>dao/*, repository/*]
      EN[JPA entities<br/>entity/*]
    end
    RC --> SV
    WC --> SV
    WC --> JSP
    JB --> SV
    SV --> DAO
    DAO --> EN
    SV --> UT
```

- **Controllers** translate HTTP into service calls. REST controllers return entities, DTOs (`dto/*`)
  or `Map`s built by `dto/Views`; web controllers put objects in the model and return a JSP name, and
  report outcomes through flash attributes (`message`, `error`) shown by `common/messages.jspf`.
- **Services** hold the business logic and transactions (`@Transactional`). They call each other
  freely; several pairs depend on each other (for example `ApprovalService` and the services whose
  requests it executes), which Spring resolves through field injection.
- **Repositories** are Spring Data interfaces, split for historical reasons between `dao` (older:
  accounts, transactions, cards, loans, term deposits, customers, holds) and `repository` (newer).
- **Entities** map to upper-case tables (`@Table(name = "ACCOUNT")`). Hibernate's naming strategy
  lower-cases them, so MySQL runs with `lower_case_table_names=1`.

## Packages

| Package | Contents |
|---|---|
| `com.hpb.cbs` | `CoreBankingApplication` |
| `config` | `SecurityConfig` (authentication and URL rules), `WebConfig` (view controllers), `StaffPasswordConfig` (forced password change interceptor) |
| `controller` | REST controllers (`/api/**`), web controllers (JSP), `GlobalExceptionHandler` |
| `service` | business services (see below) |
| `batch` | scheduled jobs |
| `entity` | JPA entities and enums (`AccountType`, `TransactionType`) |
| `dao`, `repository` | Spring Data repositories |
| `dto` | request and response objects, `Views` (entity to `Map` for JSON) |
| `exception` | `BankingException` (business rule violations, HTTP 400), `InsufficientFundsException`, `AccountNotFoundException` |
| `util` | `Constants`, `MoneyUtil`, `DateUtil`, `LedgerUtil` (ledger entry builder, references), `InterestCalculator`, `FeeSchedule`, `AccountNumberGenerator` |
| `utils` | `SecurityUtils` (current user, roles, "can act for") |

### Services

| Service | Responsibility |
|---|---|
| `AccountService` | customers and accounts: open, freeze, unfreeze, close, overdraft, balances, access checks, DTOs |
| `AccountServicingService` | maker-checker requests for unfreeze, closure, overdraft, hold release, card limit; executes them |
| `KycService` | KYC verification requests and their outcome |
| `TransactionService` | teller cash deposits and withdrawals, overdraft fee |
| `TransferService` | internal transfers |
| `PaymentService` | beneficiaries, external payments, held large payments, bulk lines, clearing simulator |
| `StandingOrderService` | standing orders: create, change, pause, resume, execute |
| `BulkPaymentService` | bulk payment files: parse, approve, process, retry |
| `ChequeService` | cheque deposits, clearing holds, returns |
| `HoldService` | place and release holds |
| `CardService` | card lifecycle, limits, authorisation, cardholder self-service |
| `CardSettlementService` | network settlement records, authorisation expiry |
| `LoanService` | loan application, disbursement, schedule, repayment, arrears |
| `LoanPayoffService` | payoff quote and early payoff; repayment preview |
| `TermDepositService` | term deposits: open, break, maturity, instructions |
| `DepositServicingService` | early-break approval requests |
| `FeeService`, `FeeArrearsService` | monthly fees; unpaid fees and their collection |
| `InterestService` | month-end savings interest |
| `ApprovalService` | the maker-checker queue: submit, approve (with limits), reject, execute |
| `StaffDirectory` | staff users, authentication source, lockout, approval limits |
| `AmlService`, `AmlCaseService` | AML alerts; cases, notes, SARs |
| `CustomerAlertService` | customer alerts, preferences, inbox |
| `DormancyService` | dormancy flagging and reactivation |
| `StatementService`, `StatementExportService` | on-screen statements; CSV and printable downloads |
| `ReversalService` | reversal requests and contra entries |
| `TillService` | teller tills |
| `BusinessCalendar` | business days, holidays, cut-offs, value dates |
| `EodService`, `GeneralLedgerService` | end of day, GL posting rules, trial balance |
| `ReconciliationService` | daily reconciliation checks and breaks |
| `ReportService` | finance and risk reports |
| `AuditService` | audit log (own transaction) |
| `NotificationService` | legacy notification hooks (log only) |

## Request flow

A typical write, for example a teller deposit through the web page:

```mermaid
sequenceDiagram
    participant B as Browser
    participant F as Spring Security filters
    participant C as TellerController
    participant T as TransactionService
    participant A as AuditService
    participant DB as Database
    B->>F: POST /teller/deposit (session cookie, _csrf)
    F->>F: authenticate session, check role TELLER, check CSRF token
    F->>C: deposit(form)
    C->>T: deposit(request) [@Transactional]
    T->>DB: lock-free read, update ACCOUNT.BALANCE, insert ACCT_TXN
    T->>A: log(...) [REQUIRES_NEW]
    A->>DB: insert AUDIT_LOG (committed separately)
    T-->>C: AccountTransaction
    C-->>B: redirect /teller with flash message
```

Controllers check ownership (`AccountService.canAccess`, `SecurityUtils.canActFor`) before calling
services. Services enforce business rules and throw `BankingException`, which
`GlobalExceptionHandler` turns into an HTTP 400 JSON body for the API; web controllers catch it and
show it as a flash error.

## Transactions and consistency

- Service methods that change money are `@Transactional` (Spring default propagation REQUIRED).
- `AuditService.log` runs in its own transaction (`REQUIRES_NEW`) so the audit record survives even
  when the business transaction rolls back.
- Batch processing that must keep partial progress deliberately avoids an outer transaction:
  `StandingOrderService.execute` and `BulkPaymentService.process` call one transactional service per
  item, so each payment commits on its own.
- Balances are stored on the account row (`ACCOUNT.BALANCE`) and every movement writes a ledger row
  (`ACCT_TXN`) with `BALANCE_AFTER`. The ledger is append-only: corrections are contra entries.
- There is no optimistic locking (`@Version`) on accounts.
- Approval payloads are stored as JSON (`APPROVAL_REQUEST.PAYLOAD`) and replayed on approval.

## Scheduling

All jobs run in the application process on a 4-thread pool (`spring.task.scheduling.pool.size`). There
is no distributed locking: running two instances against one database would run every job twice. See
[Batch jobs](07-batch-jobs.md).

## Simulated integrations

| Integration | How it is simulated |
|---|---|
| Clearing house (external payments) | `PaymentService.processClearing`, every 2 minutes: PENDING payments are SENT on their value date and SETTLED about 2 minutes later; account numbers ending `000`, or a settlement date that is not a business day, give RETURNED |
| Clearing house (cheques) | `ChequeService.processClearing`, daily: cheques drawn on accounts ending `000` are returned unpaid on the third business day |
| Card network | the network calls `/api/network/authorize` and `/api/network/settlement` (user `cardnet`) |
| Notification gateway | `CustomerAlertService` logs a line for email/SMS deliveries; messages are kept in the `NOTIFICATION` table and shown in the inbox |

## Web layer details

- Views live in `src/main/webapp/WEB-INF/jsp`, resolved with prefix `/WEB-INF/jsp/` and suffix `.jsp`.
  Sub-folders: `banking/` (customer pages), `teller/`, `admin/`, `common/` (`header.jspf`,
  `messages.jspf`).
- One stylesheet, `static/css/cbs.css`.
- The header shows links by role using `request.isUserInRole`.
- Forms carry the CSRF token as a hidden field; the bulk upload (multipart) passes it in the query
  string because the multipart body is parsed after the security filter.
- Open Session In View is on (Spring Boot default), so JSPs can navigate lazy associations.

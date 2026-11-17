# 4. Data model

The schema is owned by the DBA team. The authoritative scripts are `db/mysql/schema-mysql.sql`
(MySQL 5.7, production) and `db/uat/schema-h2.sql` (H2, UAT); they have the same tables, columns and
change history. The dev profile lets Hibernate create the schema from the entities
(`ddl-auto=create-drop`); the `uat` and `mysql` profiles only validate it (`ddl-auto=validate`) and
production runs with `ddl-auto=none`.

Each script is the baseline generated from the entities at 4.5.4 (October 2023), maintained by hand
since, followed by change-request sections: CR-2024-117 (ledger date index),
CR-2026-088 (release 4.8) and CR-2026-131 (release 4.10). 4.9 made no schema change. Existing databases
are upgraded with `db/uat/upgrade-4.10.sql` and `db/mysql/upgrade-4.10.sql`.

Types below are the H2 types; in MySQL `TIMESTAMP` is `DATETIME(6)`, `BOOLEAN` is `BIT(1)` and `CLOB` is
`LONGTEXT`. Every table has a surrogate `ID BIGINT` identity primary key unless stated.

## Entity relationships

```mermaid
erDiagram
    CUSTOMER ||--o{ ACCOUNT : owns
    CUSTOMER ||--o{ BENEFICIARY : saves
    CUSTOMER ||--o{ LOAN : borrows
    CUSTOMER ||--o{ TERM_DEPOSIT : deposits
    ACCOUNT ||--o{ ACCT_TXN : "ledger"
    ACCOUNT ||--o{ ACCOUNT_HOLD : holds
    ACCOUNT ||--o{ CARD : has
    CARD ||--o{ CARD_TXN : authorises
    ACCOUNT ||--o{ EXTERNAL_PAYMENT : sends
    ACCOUNT ||--o{ STANDING_ORDER : pays
    BENEFICIARY ||--o{ STANDING_ORDER : receives
    ACCOUNT ||--o{ LOAN : "disbursed to"
    LOAN_PRODUCT ||--o{ LOAN : "product of"
    LOAN ||--o{ LOAN_INSTALLMENT : schedule
    ACCOUNT ||--o{ TERM_DEPOSIT : "pays out to"
    ACCOUNT ||--o{ BULK_BATCH : "pays from"
    BULK_BATCH ||--o{ BULK_LINE : contains
    ACCOUNT ||--o{ CHEQUE_DEPOSIT : "paid into"
    ACCOUNT ||--o{ FEE_ARREARS : owes
    AML_CASE ||--o{ AML_ALERT : groups
    AML_CASE ||--o{ AML_CASE_NOTE : notes
    ACCT_TXN ||--o{ GL_ENTRY : "posted as"
    GL_ACCOUNT ||--o{ GL_ENTRY : "journal of"
    TELLER_TILL ||--o{ TILL_MOVEMENT : records
    RECON_RUN ||--o{ RECON_BREAK : finds
    CUSTOMER ||--o{ NOTIFICATION : receives
    CUSTOMER ||--o| NOTIFICATION_PREF : sets
```

Some links are logical rather than foreign keys: `APPROVAL_REQUEST.ACCOUNT_NUMBER`, `AML_ALERT.ACCOUNT_NUMBER`,
`AML_ALERT.CASE_ID`, `CHEQUE_DEPOSIT.HOLD_ID`, `CARD_TXN.HOLD_ID`, `ACCT_TXN.COUNTERPARTY_ACCOUNT_NUMBER`,
`NOTIFICATION.CUSTOMER_ID` and `AUDIT_LOG.ENTITY_ID`.

## Customers and accounts

### CUSTOMER

Entity `Customer`. A bank customer. `USERNAME` links the online banking login; `KYC_STATUS` is PENDING, VERIFIED or REJECTED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| CREATED_DATE | TIMESTAMP |  |
| CUSTOMER_NO | VARCHAR(20) | unique |
| DATE_OF_BIRTH | DATE |  |
| EMAIL | VARCHAR(255) |  |
| FIRST_NAME | VARCHAR(100) | required |
| KYC_STATUS | VARCHAR(20) |  |
| LAST_NAME | VARCHAR(100) |  |
| PHONE | VARCHAR(30) |  |
| USERNAME | VARCHAR(50) | unique |

### ACCOUNT

Entity `Account`. Savings or current account. `STATUS`: ACTIVE, FROZEN, DORMANT, CLOSED. `BALANCE` is the book balance.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NUMBER | VARCHAR(20) | required, unique |
| ACCOUNT_TYPE | VARCHAR(20) | required |
| BALANCE | DECIMAL(19,2) | required |
| CURRENCY | VARCHAR(3) |  |
| INTEREST_RATE | DOUBLE |  |
| LAST_INTEREST_DATE | TIMESTAMP |  |
| OPENED_DATE | DATE |  |
| OVERDRAFT_LIMIT | DECIMAL(19,2) |  |
| STATUS | VARCHAR(10) |  |
| CUSTOMER_ID | BIGINT | FK to CUSTOMER |

Indexes: `IDX_ACCOUNT_STATUS (STATUS)`.

### ACCOUNT_HOLD

Entity `AccountHold`. Reserved amount. `HOLD_TYPE`: MANUAL, LEGAL, CARD, CHEQUE. `STATUS`: ACTIVE, RELEASED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| EXPIRY_DATE | DATE |  |
| HOLD_TYPE | VARCHAR(20) |  |
| PLACED_AT | TIMESTAMP |  |
| PLACED_BY | VARCHAR(50) |  |
| REASON | VARCHAR(200) |  |
| RELEASED_AT | TIMESTAMP |  |
| RELEASED_BY | VARCHAR(50) |  |
| STATUS | VARCHAR(10) |  |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

### ACCT_TXN

Entity `AccountTransaction`. The append-only customer ledger. `TXN_TYPE` is a `TransactionType`; `AMOUNT` is always positive; `GL_POSTED_AT` is set by end of day; `REVERSAL_OF_ID` / `REVERSED_BY_ID` link reversals.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| BALANCE_AFTER | DECIMAL(19,2) |  |
| CHANNEL | VARCHAR(10) |  |
| COUNTERPARTY_ACCOUNT_NUMBER | VARCHAR(20) |  |
| CREATED_AT | TIMESTAMP | required |
| CREATED_BY | VARCHAR(50) |  |
| DESCRIPTION | VARCHAR(140) |  |
| GL_POSTED_AT | TIMESTAMP |  |
| REFERENCE | VARCHAR(40) |  |
| TXN_TYPE | VARCHAR(20) | required |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |
| VALUE_DATE | DATE |  |
| REVERSAL_OF_ID | BIGINT |  |
| REVERSED_BY_ID | BIGINT |  |

Indexes: `IDX_TXN_ACCOUNT (ACCOUNT_ID)`, `IDX_TXN_CREATED (CREATED_AT)`.

### FEE_ARREARS

Entity `FeeArrears`. Fee the account could not pay. `STATUS`: OUTSTANDING, COLLECTED, WAIVED. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| COLLECTED | DECIMAL(19,2) | required |
| CREATED_AT | TIMESTAMP |  |
| DESCRIPTION | VARCHAR(100) |  |
| SETTLED_AT | TIMESTAMP |  |
| STATUS | VARCHAR(12) |  |
| WAIVED_BY | VARCHAR(50) |  |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

Indexes: `IDX_FEE_ARREARS_STATUS (STATUS)`.

## Payments

### BENEFICIARY

Entity `Beneficiary`. Saved payee at another bank. `ACTIVE_FROM` ends the new-payee limit (4.10; null for older payees).

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NAME | VARCHAR(100) |  |
| ACCOUNT_NUMBER | VARCHAR(34) | required |
| BANK_CODE | VARCHAR(9) | required |
| CREATED_AT | TIMESTAMP |  |
| NICKNAME | VARCHAR(50) |  |
| CUSTOMER_ID | BIGINT | required, FK to CUSTOMER |
| ACTIVE_FROM | TIMESTAMP |  |
| UPDATED_AT | TIMESTAMP |  |

### EXTERNAL_PAYMENT

Entity `ExternalPayment`. Outgoing payment to another bank. `STATUS`: HELD, PENDING, SENT, SETTLED, RETURNED, REJECTED. `REQUEST_ID` is the client idempotency key.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) |  |
| BANK_CODE | VARCHAR(9) |  |
| BENEFICIARY_ACCOUNT | VARCHAR(34) |  |
| BENEFICIARY_NAME | VARCHAR(100) |  |
| COMPLETED_AT | TIMESTAMP |  |
| CREATED_AT | TIMESTAMP |  |
| CREATED_BY | VARCHAR(50) |  |
| FEE | DECIMAL(19,2) |  |
| PAYMENT_REF | VARCHAR(20) | required, unique |
| REFERENCE | VARCHAR(140) |  |
| REQUEST_ID | VARCHAR(64) |  |
| RETURN_REASON | VARCHAR(100) |  |
| SENT_AT | TIMESTAMP |  |
| STATUS | VARCHAR(10) |  |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |
| VALUE_DATE | DATE |  |

### STANDING_ORDER

Entity `StandingOrder`. Monthly payment to an HPB account (`TO_ACCOUNT_NUMBER`) or a payee (`BENEFICIARY_ID`). `STATUS`: ACTIVE, PAUSED, CANCELLED, FAILED, COMPLETED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| CREATED_BY | VARCHAR(50) |  |
| DAY_OF_MONTH | INTEGER | required |
| END_DATE | DATE |  |
| FAILURE_COUNT | INTEGER | required |
| LAST_RUN_DATE | DATE |  |
| NEXT_RUN_DATE | DATE |  |
| REFERENCE | VARCHAR(140) |  |
| STATUS | VARCHAR(10) |  |
| TO_ACCOUNT_NUMBER | VARCHAR(20) |  |
| BENEFICIARY_ID | BIGINT | FK to BENEFICIARY |
| FROM_ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

### BULK_BATCH

Entity `BulkPaymentBatch`. Uploaded bulk payment file. `STATUS`: PENDING_APPROVAL, APPROVED, PROCESSING, COMPLETED, FAILED, REJECTED. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BATCH_REF | VARCHAR(20) | required, unique |
| CREATED_AT | TIMESTAMP |  |
| CREATED_BY | VARCHAR(50) |  |
| ERROR | VARCHAR(200) |  |
| FILE_NAME | VARCHAR(100) |  |
| LINE_COUNT | INTEGER | required |
| PROCESSED_AT | TIMESTAMP |  |
| STATUS | VARCHAR(20) |  |
| TOTAL_AMOUNT | DECIMAL(19,2) | required |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

### BULK_LINE

Entity `BulkPaymentLine`. One payment in a bulk file. `STATUS`: PENDING, PAID, FAILED; `PAYMENT_REF` is the payment or transfer reference. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NAME | VARCHAR(100) |  |
| ACCOUNT_NUMBER | VARCHAR(34) | required |
| AMOUNT | DECIMAL(19,2) | required |
| BANK_CODE | VARCHAR(9) | required |
| ERROR | VARCHAR(200) |  |
| LINE_NO | INTEGER | required |
| PAYMENT_REF | VARCHAR(40) |  |
| REFERENCE | VARCHAR(140) |  |
| STATUS | VARCHAR(10) |  |
| BATCH_ID | BIGINT | required, FK to BULK_BATCH |

Indexes: `IDX_BULK_LINE_BATCH (BATCH_ID)`.

### CHEQUE_DEPOSIT

Entity `ChequeDeposit`. Cheque paid in at a branch. `STATUS`: DEPOSITED, CLEARED, RETURNED; `HOLD_ID` is its CHEQUE hold. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| CHEQUE_NUMBER | VARCHAR(10) |  |
| CHEQUE_REF | VARCHAR(20) | required, unique |
| CLEAR_DATE | DATE |  |
| CLEARED_AT | TIMESTAMP |  |
| DEPOSITED_AT | TIMESTAMP |  |
| DEPOSITED_BY | VARCHAR(50) |  |
| DRAWER_ACCOUNT | VARCHAR(34) | required |
| DRAWER_BANK_CODE | VARCHAR(9) | required |
| HOLD_ID | BIGINT |  |
| RETURN_REASON | VARCHAR(100) |  |
| RETURNED_AT | TIMESTAMP |  |
| STATUS | VARCHAR(10) |  |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

Indexes: `IDX_CHEQUE_STATUS (STATUS)`.

## Cards

### CARD

Entity `Card`. Debit card. `STATUS`: INACTIVE, ACTIVE, BLOCKED, LOST. `EXPIRY` is MM/yy. 4.10 added online purchases, travel notice and replacement.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BLOCK_REASON | VARCHAR(100) |  |
| CARD_NUMBER | VARCHAR(19) | required, unique |
| CARDHOLDER_NAME | VARCHAR(100) |  |
| DAILY_LIMIT | DECIMAL(19,2) |  |
| EXPIRY | VARCHAR(5) |  |
| ISSUED_DATE | DATE |  |
| STATUS | VARCHAR(10) |  |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |
| ONLINE_ENABLED | BOOLEAN |  |
| REPLACED_BY | VARCHAR(19) |  |
| TRAVEL_FROM | DATE |  |
| TRAVEL_NOTE | VARCHAR(100) |  |
| TRAVEL_TO | DATE |  |

### CARD_TXN

Entity `CardTransaction`. Card authorisation or force-post. `RESULT`: APPROVED, DECLINED. `STATUS`: AUTHORISED, SETTLED, EXPIRED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) |  |
| CHANNEL | VARCHAR(5) |  |
| CREATED_AT | TIMESTAMP |  |
| DECLINE_REASON | VARCHAR(50) |  |
| LEDGER_REFERENCE | VARCHAR(40) |  |
| MERCHANT | VARCHAR(100) |  |
| RESULT | VARCHAR(10) |  |
| CARD_ID | BIGINT | required, FK to CARD |
| STATUS | VARCHAR(12) |  |
| AUTH_CODE | VARCHAR(6) |  |
| HOLD_ID | BIGINT |  |
| SETTLED_AMOUNT | DECIMAL(19,2) |  |
| SETTLED_AT | TIMESTAMP |  |

## Lending and deposits

### LOAN_PRODUCT

Entity `LoanProduct`. Loan product and its rate, limits and late fee.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACTIVE | BOOLEAN | required |
| ANNUAL_RATE | DECIMAL(7,4) |  |
| CODE | VARCHAR(10) | required, unique |
| LATE_FEE | DECIMAL(19,2) |  |
| MAX_AMOUNT | DECIMAL(19,2) |  |
| MAX_TERM_MONTHS | INTEGER | required |
| NAME | VARCHAR(100) |  |

### LOAN

Entity `Loan`. Instalment loan. `STATUS`: APPLIED, ACTIVE, REJECTED, CLOSED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ANNUAL_RATE | DECIMAL(7,4) |  |
| APPLIED_DATE | TIMESTAMP |  |
| APPROVED_BY | VARCHAR(50) |  |
| CLOSED_DATE | DATE |  |
| DISBURSED_DATE | DATE |  |
| LOAN_NUMBER | VARCHAR(20) | required, unique |
| MONTHLY_INSTALLMENT | DECIMAL(19,2) |  |
| OUTSTANDING_PRINCIPAL | DECIMAL(19,2) |  |
| PRINCIPAL | DECIMAL(19,2) | required |
| PURPOSE | VARCHAR(200) |  |
| STATUS | VARCHAR(10) |  |
| TERM_MONTHS | INTEGER | required |
| ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |
| CUSTOMER_ID | BIGINT | required, FK to CUSTOMER |
| PRODUCT_ID | BIGINT | required, FK to LOAN_PRODUCT |

### LOAN_INSTALLMENT

Entity `LoanInstallment`. Schedule line. `STATUS`: PENDING, OVERDUE, PAID.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| DUE_DATE | DATE |  |
| INSTALLMENT_NO | INTEGER | required |
| INTEREST_DUE | DECIMAL(19,2) |  |
| LATE_FEE | DECIMAL(19,2) |  |
| PAID_AMOUNT | DECIMAL(19,2) |  |
| PAID_DATE | DATE |  |
| PRINCIPAL_DUE | DECIMAL(19,2) |  |
| STATUS | VARCHAR(10) |  |
| TOTAL_DUE | DECIMAL(19,2) |  |
| LOAN_ID | BIGINT | required, FK to LOAN |

### TERM_DEPOSIT

Entity `TermDeposit`. Fixed-term deposit. `STATUS`: ACTIVE, MATURED, BROKEN.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ANNUAL_RATE | DECIMAL(7,4) |  |
| AUTO_RENEW | BOOLEAN |  |
| CLOSED_DATE | DATE |  |
| DEPOSIT_NUMBER | VARCHAR(20) | required, unique |
| INTEREST_PAID | DECIMAL(19,2) |  |
| MATURITY_DATE | DATE |  |
| PRINCIPAL | DECIMAL(19,2) | required |
| START_DATE | DATE |  |
| STATUS | VARCHAR(10) |  |
| TERM_MONTHS | INTEGER | required |
| CUSTOMER_ID | BIGINT | required, FK to CUSTOMER |
| PAYOUT_ACCOUNT_ID | BIGINT | required, FK to ACCOUNT |

## Controls and compliance

### APPROVAL_REQUEST

Entity `ApprovalRequest`. Maker-checker request. `REQUEST_TYPE`: see the approvals table in Business rules. `STATUS`: PENDING, APPROVED, REJECTED. `PAYLOAD` is JSON.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NUMBER | VARCHAR(20) |  |
| AMOUNT | DECIMAL(19,2) |  |
| CHECKER_USERNAME | VARCHAR(50) |  |
| CREATED_AT | TIMESTAMP |  |
| DECIDED_AT | TIMESTAMP |  |
| DECISION_COMMENT | VARCHAR(200) |  |
| MAKER_USERNAME | VARCHAR(50) | required |
| PAYLOAD | CLOB |  |
| REQUEST_TYPE | VARCHAR(20) | required |
| STATUS | VARCHAR(10) |  |
| SUMMARY | VARCHAR(200) |  |

### AUDIT_LOG

Entity `AuditLog`. Audit trail of significant actions.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACTION | VARCHAR(50) | required |
| DETAILS | VARCHAR(1000) |  |
| ENTITY_ID | BIGINT |  |
| ENTITY_TYPE | VARCHAR(30) |  |
| TIMESTAMP | TIMESTAMP |  |
| USERNAME | VARCHAR(50) |  |

### AML_ALERT

Entity `AmlAlert`. AML alert. `RULE`: LARGE_CASH, STRUCTURING. `STATUS`: OPEN, CLEARED, ESCALATED. `CASE_ID` (4.10).

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NUMBER | VARCHAR(20) |  |
| AMOUNT | DECIMAL(19,2) |  |
| CREATED_AT | TIMESTAMP |  |
| DETAILS | VARCHAR(500) |  |
| REVIEWED_AT | TIMESTAMP |  |
| REVIEWED_BY | VARCHAR(50) |  |
| RULE | VARCHAR(20) | required |
| STATUS | VARCHAR(10) |  |
| CASE_ID | BIGINT |  |

### AML_CASE

Entity `AmlCase`. AML investigation. `STATUS`: OPEN, INVESTIGATING, SAR_PENDING, SAR_FILED, CLOSED. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNT_NUMBER | VARCHAR(20) | required |
| ASSIGNED_TO | VARCHAR(50) |  |
| CASE_REF | VARCHAR(20) | required, unique |
| CLOSED_AT | TIMESTAMP |  |
| CUSTOMER_NAME | VARCHAR(100) |  |
| OPENED_AT | TIMESTAMP |  |
| OPENED_BY | VARCHAR(50) |  |
| OUTCOME | VARCHAR(200) |  |
| SAR_REFERENCE | VARCHAR(30) |  |
| STATUS | VARCHAR(15) |  |

Indexes: `IDX_AML_CASE_ACCOUNT (ACCOUNT_NUMBER)`.

### AML_CASE_NOTE

Entity `AmlCaseNote`. Investigation note on a case. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AUTHOR | VARCHAR(50) |  |
| CASE_ID | BIGINT | required |
| CREATED_AT | TIMESTAMP |  |
| NOTE | VARCHAR(1000) |  |

Indexes: `IDX_AML_CASE_NOTE_CASE (CASE_ID)`.

### STAFF_USER

Entity `StaffUser`. Staff login managed in the application. `ROLE`: TELLER, SUPERVISOR, ADMIN. `STATUS`: ACTIVE, LOCKED, DISABLED. `PASSWORD_HASH` is `{bcrypt}...`. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| APPROVAL_LIMIT | DECIMAL(19,2) |  |
| CREATED_AT | TIMESTAMP |  |
| CREATED_BY | VARCHAR(50) |  |
| FAILED_LOGINS | INTEGER | required |
| FULL_NAME | VARCHAR(100) |  |
| LAST_LOGIN_AT | TIMESTAMP |  |
| MUST_CHANGE_PASSWORD | BOOLEAN | required |
| PASSWORD_CHANGED_AT | TIMESTAMP |  |
| PASSWORD_HASH | VARCHAR(100) | required |
| ROLE | VARCHAR(12) | required |
| STATUS | VARCHAR(10) |  |
| USERNAME | VARCHAR(50) | required, unique |

## Accounting and operations

### GL_ACCOUNT

Entity `GlAccount`. General ledger account (chart of accounts).

| Column | Type | Notes |
|---|---|---|
| CODE | VARCHAR(10) | required |
| ACCOUNT_CLASS | VARCHAR(10) |  |
| NAME | VARCHAR(100) |  |

Primary key: `CODE`.

### GL_ENTRY

Entity `GlEntry`. GL journal line, two per ledger row; `TXN_ID` links the ledger row.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| CREDIT | DECIMAL(19,2) |  |
| DEBIT | DECIMAL(19,2) |  |
| GL_CODE | VARCHAR(10) | required |
| JOURNAL_DATE | DATE | required |
| NARRATIVE | VARCHAR(140) |  |
| SOURCE_TXN_ID | BIGINT |  |

Indexes: `IDX_GL_DATE (JOURNAL_DATE)`.

### EOD_RUN

Entity `EodRun`. End-of-day run record.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BUSINESS_DATE | DATE |  |
| COMPLETED_AT | TIMESTAMP |  |
| RUN_BY | VARCHAR(50) |  |
| STARTED_AT | TIMESTAMP |  |
| TOTAL_CREDITS | DECIMAL(19,2) |  |
| TOTAL_DEBITS | DECIMAL(19,2) |  |
| TRANSACTIONS_POSTED | INTEGER | required |

### INTEREST_RUN

Entity `InterestRun`. Month-end interest run, one per period.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACCOUNTS_PROCESSED | INTEGER | required |
| COMPLETED_AT | TIMESTAMP |  |
| PERIOD | VARCHAR(7) | required |
| STARTED_AT | TIMESTAMP |  |
| TOTAL_INTEREST | DECIMAL(19,2) |  |
| TRIGGERED_BY | VARCHAR(50) |  |

### RECON_RUN

Entity `ReconRun`. Daily reconciliation run.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BREAKS_FOUND | INTEGER | required |
| BUSINESS_DATE | DATE | required |
| CHECKS_RUN | INTEGER | required |
| COMPLETED_AT | TIMESTAMP |  |
| RUN_BY | VARCHAR(50) |  |
| STARTED_AT | TIMESTAMP |  |
| STATUS | VARCHAR(10) |  |

### RECON_BREAK

Entity `ReconBreak`. Reconciliation difference. `CHECK_TYPE` (LEDGER_BALANCE, GL_MOVEMENT, UNPOSTED, CARD_AUTH_AGED, TILL); `STATUS`: OPEN, RESOLVED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| ACTUAL | DECIMAL(19,2) |  |
| BUSINESS_DATE | DATE | required |
| CHECK_TYPE | VARCHAR(20) | required |
| CREATED_AT | TIMESTAMP |  |
| DETAILS | VARCHAR(200) |  |
| DIFFERENCE | DECIMAL(19,2) |  |
| EXPECTED | DECIMAL(19,2) |  |
| ITEM_REF | VARCHAR(40) |  |
| RESOLUTION_NOTE | VARCHAR(200) |  |
| RESOLVED_AT | TIMESTAMP |  |
| RESOLVED_BY | VARCHAR(50) |  |
| RUN_ID | BIGINT |  |
| STATUS | VARCHAR(10) |  |

Indexes: `IDX_RECON_BREAK_DATE (BUSINESS_DATE)`.

### TELLER_TILL

Entity `TellerTill`. A teller's till for a business day. `STATUS`: OPEN, CLOSED.

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BRANCH_CODE | VARCHAR(3) |  |
| BUSINESS_DATE | DATE | required |
| CASH_IN | DECIMAL(19,2) |  |
| CASH_OUT | DECIMAL(19,2) |  |
| CLOSED_AT | TIMESTAMP |  |
| CLOSED_BY | VARCHAR(50) |  |
| DECLARED_CASH | DECIMAL(19,2) |  |
| OPENED_AT | TIMESTAMP |  |
| OPENING_CASH | DECIMAL(19,2) |  |
| STATUS | VARCHAR(10) |  |
| TELLER_USERNAME | VARCHAR(50) | required |
| TILL_CODE | VARCHAR(12) | required |
| VARIANCE | DECIMAL(19,2) |  |
| VAULT_IN | DECIMAL(19,2) |  |
| VAULT_OUT | DECIMAL(19,2) |  |

Indexes: `IDX_TILL_DATE (BUSINESS_DATE)`.

### TILL_MOVEMENT

Entity `TillMovement`. Cash movement on a till (cash in/out, vault in/out).

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| AMOUNT | DECIMAL(19,2) | required |
| CREATED_AT | TIMESTAMP |  |
| CREATED_BY | VARCHAR(50) |  |
| MOVEMENT_TYPE | VARCHAR(10) | required |
| REFERENCE | VARCHAR(40) |  |
| TILL_ID | BIGINT | required |

Indexes: `IDX_TILL_MOVEMENT_TILL (TILL_ID)`.

### BANK_HOLIDAY

Entity `BankHoliday`. Non-business days other than weekends.

| Column | Type | Notes |
|---|---|---|
| HOLIDAY_DATE | DATE | required |
| NAME | VARCHAR(60) | required |

Primary key: `HOLIDAY_DATE`.

## Customer alerts

### NOTIFICATION

Entity `Notification`. Customer alert. `EVENT`: LARGE_DEBIT, LOW_BALANCE, CARD_DECLINED, REQUEST_DECIDED. (4.10)

| Column | Type | Notes |
|---|---|---|
| ID | BIGINT | identity |
| BODY | VARCHAR(1000) |  |
| CHANNELS | VARCHAR(20) |  |
| CREATED_AT | TIMESTAMP |  |
| CUSTOMER_ID | BIGINT | required |
| EVENT | VARCHAR(20) | required |
| READ_AT | TIMESTAMP |  |
| SUBJECT | VARCHAR(150) |  |

Indexes: `IDX_NOTIFICATION_CUSTOMER (CUSTOMER_ID)`.

### NOTIFICATION_PREF

Entity `NotificationPreference`. Customer alert settings; no row means the defaults. (4.10)

| Column | Type | Notes |
|---|---|---|
| CUSTOMER_ID | BIGINT | required |
| CARD_DECLINES | BOOLEAN | required |
| EMAIL_ENABLED | BOOLEAN | required |
| LARGE_DEBIT_THRESHOLD | DECIMAL(19,2) |  |
| LOW_BALANCE_THRESHOLD | DECIMAL(19,2) |  |
| REQUEST_OUTCOMES | BOOLEAN | required |
| SMS_ENABLED | BOOLEAN | required |

Primary key: `CUSTOMER_ID`.

### NOTIFICATION_CURSOR

Entity `NotificationCursor`. Last row read by the alert job per source (ACCT_TXN, CARD_TXN, AUDIT_LOG). (4.10)

| Column | Type | Notes |
|---|---|---|
| SOURCE | VARCHAR(30) | required |
| LAST_ID | BIGINT | required |

Primary key: `SOURCE`.

## Chart of accounts (GL)

| Code | Account |
|---|---|
| 1000 | Cash |
| 1100 | Clearing |
| 1200 | Loans |
| 2000 | Customer deposits |
| 2100 | Term deposits |
| 2900 | Transfer suspense |
| 4100 | Fee income |
| 5000 | Interest expense |
| 5900 | Cash differences (till over/short) |

The posting rule for each transaction type is in [Business rules](03-business-rules.md#33-ledger-value-dates-and-the-general-ledger).

## Seed and volume data

- `src/main/resources/data.sql`: the small dev dataset (six customers, eight accounts, cards, loans,
  term deposits, payees, standing orders, GL accounts, staff users). Loaded by the dev profile and as the
  first layer of UAT.
- `db/uat/volume-data.sql` and `volume-data-4.8.sql`: the production-sized UAT dataset (about 20k
  customers, 30k accounts, 1.4M ledger rows). See the [UAT runbook](../ops/uat-runbook.md).
- `ops/mysql/load-mysql.sh` copies an H2 database (UAT or dev) into MySQL.

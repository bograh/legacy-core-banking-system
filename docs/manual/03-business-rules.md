# 3. Business rules

This chapter describes how each product and process works. Where a value is configurable, the
property is given; see [Configuration](09-configuration.md).

## 3.1 Customers and KYC

- A customer has a customer number (`C` + 6 digits), names, contact details, an optional online
  banking `USERNAME` (customers with a username can log in), date of birth and a KYC status.
- KYC status: `PENDING`, `VERIFIED`, `REJECTED`. New customers created at the branch always start
  `PENDING` and a `KYC_VERIFICATION` request is submitted for a second officer. The onboarding form can
  also ask for an account (savings or current, with opening deposit); it is opened when KYC is approved.
- A rejected or pending customer can be resubmitted from the customer screen. Only one verification
  request per customer can be pending. A verified customer cannot be resubmitted.
- Accounts and loans can only be opened for `VERIFIED` customers.

## 3.2 Accounts

| Item | Rule |
|---|---|
| Types | `SAVINGS`, `CURRENT` (`AccountType`) |
| Numbers | 10 digits, generated |
| Savings | minimum opening deposit 100.00; default interest rate 2% p.a.; no overdraft |
| Current | default arranged overdraft 500.00; above 5,000.00 needs credit approval (not available through account opening) |
| Statuses | `ACTIVE`, `FROZEN`, `DORMANT`, `CLOSED` |

**Balances.** Book balance is `ACCOUNT.BALANCE`. Available balance = book balance - active holds.
Spending power = available balance + unused arranged overdraft (current accounts only).

**Lifecycle.**

```mermaid
stateDiagram-v2
    [*] --> ACTIVE: open (customer VERIFIED)
    ACTIVE --> FROZEN: freeze (immediate, reason required)
    FROZEN --> ACTIVE: unfreeze (ACCOUNT_UNFREEZE approval)
    ACTIVE --> DORMANT: no customer activity for 12 months (nightly job)
    DORMANT --> ACTIVE: reactivation (ID seen, REACTIVATION approval)
    ACTIVE --> CLOSED: closure (ACCOUNT_CLOSURE approval)
    FROZEN --> CLOSED: closure (ACCOUNT_CLOSURE approval)
```

- Only `ACTIVE` accounts can be debited or credited by payments, transfers, cash, cheques and card
  authorisations.
- **Closure** requires a zero balance and no active legal or manual holds. On closure the account's
  cards are blocked.
- **Overdraft changes** go through an `OVERDRAFT_CHANGE` approval.
- **Dormancy:** an `ACTIVE` account opened more than `cbs.dormancy.months` (12) months ago with no
  branch or online (`BRANCH`, `API` channel) ledger entry in that period becomes `DORMANT` in the nightly
  job (switch off with `cbs.dormancy.flag-accounts=false`). Reactivation needs the ID document recorded
  by a teller and a second approver. A dormant account with a balance for 5 years or more is reported as
  unclaimed property.

## 3.3 Ledger, value dates and the general ledger

Every money movement writes an `ACCT_TXN` row: account, type, amount (always positive), balance after,
description, reference, counterparty account, created at/by, channel (`BRANCH`, `API`, `BATCH`) and
value date. Rows are never edited or deleted.

**Transaction types** (`TransactionType`), with direction and GL posting rule:

| Type | Direction | GL debit | GL credit |
|---|---|---|---|
| `DEPOSIT` | credit | 1000 Cash | 2000 Customer deposits |
| `WITHDRAWAL` | debit | 2000 | 1000 |
| `TRANSFER_IN` | credit | 2900 Transfer suspense | 2000 |
| `TRANSFER_OUT` | debit | 2000 | 2900 |
| `INTEREST` | credit | 5000 Interest expense | 2000 |
| `FEE` | debit | 2000 | 4100 Fee income |
| `TD_OPEN` | debit | 2000 | 2100 Term deposits |
| `TD_PAYOUT` | credit | 2100 | 2000 |
| `LOAN_DISBURSEMENT` | credit | 1200 Loans | 2000 |
| `LOAN_REPAYMENT` | debit | 2000 | 1200 |
| `CARD` | debit | 2000 | 1100 Clearing |
| `EXTERNAL_OUT` | debit | 2000 | 1100 |
| `EXTERNAL_RETURN` | credit | 1100 | 2000 |
| `REVERSAL_DEBIT`, `REVERSAL_CREDIT` | debit / credit | the original entry's rule, reversed | |
| `CHEQUE_DEPOSIT` | credit | 1100 | 2000 |
| `CHEQUE_RETURN` | debit | 2000 | 1100 |

**Business calendar.** Weekends and the dates in `BANK_HOLIDAY` are not business days. Branch and
internal entries booked after the branch cut-off (`cbs.cutoff.branch`, 17:00 bank time), or on a
non-business day, are value-dated the next business day. External payments use the payments cut-off
(`cbs.cutoff.payments`, 15:30). Admins maintain holidays through `/api/admin/calendar`.

**End of day** posts every ledger row not yet posted (`GL_POSTED_AT` null) up to the end of the
business date to the GL (two `GL_ENTRY` rows per ledger row), records an `EOD_RUN`, and catches up
earlier days. The trial balance sums GL entries up to a date.

## 3.4 Cash at the branch and tills

- **Deposits** credit the account (`DEPOSIT`, channel `BRANCH`) and are screened for AML.
- **Withdrawals**: single transaction limit 10,000.00. Savings accounts cannot go below zero available;
  current accounts cannot go beyond the arranged overdraft. A withdrawal of 5,000.00 or more becomes a
  `LARGE_WITHDRAWAL` approval request and is paid when approved.
- **Overdraft fee:** 35.00 each time a withdrawal leaves the balance negative.
- A balance below 50.00 after a withdrawal triggers the legacy low-balance hook (log only).
- **Tills:** a teller opens a till with counted cash; branch cash in and out is recorded against it;
  vault transfers move cash in or out; at close the teller declares the counted cash and the variance is
  journalled to GL 5900 (over/short). Phase 1 records only (`cbs.tills.enforce=false`): cash is accepted
  without an open till, with a warning. Variances above `cbs.tills.variance-alert` (100.00) are flagged.

## 3.5 Holds

| Type | Placed by | Released by |
|---|---|---|
| `MANUAL` | staff | staff, immediately |
| `LEGAL` (court orders, garnishees) | staff | `HOLD_RELEASE` approval |
| `CARD` | card authorisation | settlement record or expiry (`cbs.cards.auth-hold-days`, 7) |
| `CHEQUE` | cheque deposit | cheque clearing, or return |

A hold may have an expiry date; after it the hold no longer reduces the available balance.

## 3.6 Transfers

Internal transfers move money between two HPB accounts in one transaction (`TRANSFER_OUT` and
`TRANSFER_IN` with a shared reference). Customers may only transfer from their own accounts. The
destination must exist and be active.

## 3.7 Payees and external payments

- **Payees (beneficiaries)** belong to a customer: routing number (9 digits, ABA checksum), account
  number (up to 34), name, nickname. HPB's own routing number (011000015) is refused (use a transfer).
- **New-payee limit:** for 24 hours after a payee is added (`ACTIVE_FROM`), payments to it over 500.00
  are refused (`Constants.PAYEE_COOLING_OFF_HOURS`, `NEW_PAYEE_LIMIT`). Payees added before 4.10 have no
  `ACTIVE_FROM` and are not limited. Payees can be edited (name, nickname, routing and account number);
  a payee with active or paused standing orders cannot be deleted.
- **External payments** need a payee of the account holder, a positive amount and enough spending power
  for amount + fee (1.50). The account is debited (`EXTERNAL_OUT` + `FEE`), and the payment is created
  `PENDING` with a value date from the payments cut-off.
- **Idempotency:** a client sends a `requestId`; a repeat of a settled request returns the earlier payment.
- **Large payments:** 5,000.00 or more (`Constants.APPROVAL_THRESHOLD`) is recorded `HELD` with nothing
  debited and a `LARGE_PAYMENT` approval request. On approval it is debited and continues as normal; on
  rejection it ends `REJECTED`. Standing orders are not held.

**Payment lifecycle:**

```mermaid
stateDiagram-v2
    [*] --> HELD: 5,000.00 or more
    [*] --> PENDING: under 5,000.00
    HELD --> PENDING: approved (debited now)
    HELD --> REJECTED: rejected
    PENDING --> SENT: value date reached (clearing job)
    SENT --> SETTLED: about 2 minutes later
    SENT --> RETURNED: account ends 000, or settlement date not a business day (amount refunded, fee kept)
```

## 3.8 Standing orders

- Monthly, on a day of the month (1-31; shorter months use their last day), to an HPB account or a payee,
  with optional start and end dates and a reference.
- Executed by the 06:00 job through the normal transfer and payment services. A failure increments a
  counter; after 3 consecutive failures the order becomes `FAILED`. Past the end date it becomes
  `COMPLETED`.
- Customers can change the amount, day and end date, pause, resume (missed payments are not made up; the
  next run is the next occurrence on or after today) and cancel.
- Statuses: `ACTIVE`, `PAUSED`, `CANCELLED`, `FAILED`, `COMPLETED`.

## 3.9 Bulk and payroll payments

- A customer uploads a CSV from one of their accounts: `routing number, account number, name, amount,
  reference`, optional header row, up to 500 lines. Every line is validated (amount, routing checksum,
  account number; lines with routing 011000015 must be an existing HPB account). Any invalid line rejects
  the file, listing up to 5 errors.
- The file becomes a batch (`PENDING_APPROVAL`) with a `BULK_PAYMENT` approval request for the total.
- After approval (`APPROVED`) the bulk job pays the lines in order: HPB lines as internal transfers,
  others as external payments with a 0.50 fee each. Each line commits on its own.
- If a line fails (usually insufficient funds) the batch stops `FAILED` with the error; earlier lines stay
  paid. The customer can **Retry** once the problem is fixed. Otherwise the batch ends `COMPLETED`.
- Statuses: batch `PENDING_APPROVAL`, `APPROVED`, `PROCESSING`, `COMPLETED`, `FAILED`, `REJECTED`; line
  `PENDING`, `PAID`, `FAILED`.

## 3.10 Cheques

- Tellers pay in cheques drawn on other banks (valid routing number, not HPB). The account is credited at
  once (`CHEQUE_DEPOSIT`, channel `BRANCH`) and a `CHEQUE` hold for the amount is placed until the
  funds-available date, `cbs.cheques.clearing-days` (3) days later. The receipt shows that date.
- The daily clearing job (07:00) first applies returns, then marks due cheques `CLEARED` and releases
  their holds.
- A returned cheque is debited back (`CHEQUE_RETURN`) with a 15.00 fee and marked `RETURNED`. Back office
  can enter returns by hand; the simulator returns cheques drawn on accounts ending `000` on the third
  business day after deposit.

## 3.11 Cards

- Debit cards are issued by staff on an account: 16-digit number, expiry 3 years ahead printed `MM/yy`,
  status `INACTIVE` until activated, daily limit 1,000.00.
- Statuses: `INACTIVE`, `ACTIVE`, `BLOCKED`, `LOST`.
- **Limit:** up to 5,000.00. Lowering takes effect at once; raising is a `CARD_LIMIT` approval request.
- **Authorisation** (from the network) is declined (with ISO-style codes) when the card is unknown (14),
  not active (62), online purchase switched off for an `ECOM` request (62), expired (54), amount not
  positive (13), daily limit exceeded (61), account not active (62) or spending power too low (51).
  Approved code 00.
  - ATM: the account is debited immediately (`CARD`).
  - POS and other channels: a `CARD` hold is placed; the settlement record later releases it and debits
    the settled amount. Settlement records with no matching authorisation are debited directly.
    Authorisations not settled within 7 days expire and their holds are released.
- **Cardholder self-service:** freeze and unfreeze (only a freeze the cardholder made; bank blocks need
  staff), report lost or stolen (card becomes `LOST` for good; a replacement is issued inactive on the
  same account with the same limit and online setting), switch online purchases on or off, record a
  travel notice of up to 90 days (stored for the fraud team; not used to decide authorisations).

## 3.12 Loans

- **Products** (`LOAN_PRODUCT`): code, name, annual rate, maximum amount and term, late fee, active flag.
  Dev data: PERSONAL 12.5% (50,000, 60 m), AUTO 8.9% (80,000, 72 m), SME 10% (250,000, 84 m).
- **Application:** by the customer (online or API) or a teller, against an active account of a verified
  customer; term from 3 months to the product maximum. The loan is `APPLIED` and a `LOAN` approval
  request is submitted. The online form can show the repayments first (monthly instalment, total
  repayable, total interest).
- **Approval** disburses the principal to the account (`LOAN_DISBURSEMENT`), creates the annuity schedule
  (first instalment one month after disbursement; interest on the balance each month at rate / 12) and
  makes the loan `ACTIVE`. Rejection makes it `REJECTED`.
- **Repayments** pay the oldest unpaid instalments first and cannot exceed the amount due. An instalment
  fully paid becomes `PAID`; the loan closes when outstanding principal reaches zero.
- **Arrears:** the 02:00 job marks instalments past due `OVERDUE` and charges the product late fee once.
- **Early payoff:** the quote for a settlement date is instalments due and unpaid + principal not yet due
  + interest on that principal since the last instalment date + an early repayment fee of 1% of that
  principal (none when 3 or fewer instalments remain). Paying off debits the quote, marks every
  instalment `PAID` and closes the loan.
- Statuses: loan `APPLIED`, `ACTIVE`, `REJECTED`, `CLOSED`; instalment `PENDING`, `OVERDUE`, `PAID`.

## 3.13 Term deposits

- Rate card (`TermDepositService.RATE_CARD`): 3 months 3.00%, 6 months 3.75%, 12 months 4.50%, 24 months
  5.00%. Minimum 1,000.00, taken from an active account (`TD_OPEN`).
- **Maturity** (01:00 job): principal plus simple interest (actual/365) is paid to the payout account
  (`TD_PAYOUT`) and the deposit becomes `MATURED`; with auto-renew the total is re-deposited for the same
  term at the current rate.
- **Maturity instruction:** the depositor can switch between renew and pay out and choose the payout
  account (one of their own).
- **Early break:** a `TD_BREAK` approval request; when approved the deposit pays principal plus interest
  for the days elapsed at the contract rate minus 1% and becomes `BROKEN`. The customer sees the amount
  before asking.

## 3.14 Fees and interest

| Fee | Amount | When |
|---|---|---|
| Overdraft fee | 35.00 | withdrawal into a negative balance |
| Monthly maintenance | 5.00 | current accounts with a balance under 1,000.00, 1st of the month |
| Excess transactions | 0.50 each | customer transactions (branch, online) above 20 in the month |
| External payment | 1.50 | per payment |
| Bulk external line | 0.50 | per line |
| Returned cheque | 15.00 | per return |

Fee values for overdraft, maintenance and free transactions come from `FeeSchedule` in
`legacy-context.xml`.

**Fee arrears:** when a monthly fee is more than the account's spending power, the payable part is
charged and the rest is recorded as `FEE_ARREARS` (`OUTSTANDING`). Every 30 minutes the arrears job
collects from the available balance (not the overdraft) of active accounts, oldest first, until
`COLLECTED`. Staff can waive arrears with a reason (`WAIVED`).

**Interest:** savings accounts earn interest at the account rate, actual/365 daily accrual, posted at
month end (00:05 on the 1st) for the previous month (`INTEREST`). Each run is recorded in `INTEREST_RUN`.

## 3.15 Approvals (maker-checker)

A request is stored with its type, account, amount, a JSON payload and a summary. It is executed only
when a different member of staff approves it; rejecting it may trigger a follow-up (see table).

| Type | Raised by | On approval | On rejection |
|---|---|---|---|
| `LARGE_WITHDRAWAL` | teller, withdrawal of 5,000.00 or more | withdrawal is paid | nothing |
| `OVERDRAFT_CHANGE` | staff | new limit applied | nothing |
| `LOAN` | customer or staff application | disbursement | loan `REJECTED` |
| `REVERSAL` | teller | contra entries posted | nothing |
| `ACCOUNT_UNFREEZE` | staff | account `ACTIVE` | nothing |
| `ACCOUNT_CLOSURE` | staff | account `CLOSED`, cards blocked | nothing |
| `HOLD_RELEASE` | staff, legal hold | hold released | nothing |
| `KYC_VERIFICATION` | onboarding | customer `VERIFIED`, requested account opened | customer `REJECTED` |
| `LARGE_PAYMENT` | external payment of 5,000.00 or more | payment debited and sent | payment `REJECTED` |
| `CARD_LIMIT` | raising a card limit | new limit | nothing |
| `TD_BREAK` | customer or teller | deposit broken and paid | nothing |
| `REACTIVATION` | teller (ID seen) | dormant account `ACTIVE` | nothing |
| `BULK_PAYMENT` | customer upload | batch `APPROVED`, paid by the job | batch `REJECTED` |
| `SAR_FILING` | AML investigator | case `SAR_FILED` with a SAR reference (ADMIN approver only) | case back to `INVESTIGATING` |

- The maker cannot approve their own request.
- **Approval limits:** the request amount must be within the approver's limit. Defaults by role:
  teller 10,000.00, supervisor 100,000.00, admin no limit; a staff user can have their own limit. The
  users configured in `SecurityConfig` get their role default.
- A request is decided once (`PENDING` to `APPROVED` or `REJECTED`); decisions are audited.

## 3.16 Reversals

A teller asks for a reversal of a deposit, withdrawal, transfer (both legs) or fee from the last 30 days
(`ReversalService.MAX_AGE_DAYS`); older entries need a data-fix change request. On approval contra
entries (`REVERSAL_DEBIT` / `REVERSAL_CREDIT`) are posted with the original's value date and linked
both ways (`REVERSAL_OF_ID`, `REVERSED_BY_ID`). Card transactions go through disputes and external
payments through a recall instead.

## 3.17 AML

- **Alerts:** any single branch cash deposit, or any cash withdrawal, of 10,000.00 or more (`LARGE_CASH`), and
  3 or more branch cash deposits totalling 10,000.00 or more in 24 hours (`STRUCTURING`).
- Compliance reviews alerts: `CLEARED`, or escalate them into a **case**. All open alerts on one account
  share one open case.
- **Cases:** `OPEN` → `INVESTIGATING` (assigned) → `CLOSED` (no further action, with a reason) or
  `SAR_PENDING` (SAR requested with grounds) → `SAR_FILED` (approved by an ADMIN, the MLRO). A rejected
  SAR goes back to `INVESTIGATING`. Every step is noted on the case.
- Investigators must not tell the customer (tipping off).

## 3.18 Customer alerts

| Alert | When | Default |
|---|---|---|
| `LARGE_DEBIT` | a debit of the threshold or more | 1,000.00 |
| `LOW_BALANCE` | the balance falls below the threshold | 100.00 |
| `CARD_DECLINED` | a card authorisation is declined | on |
| `REQUEST_DECIDED` | a decision on the customer's payment, loan, deposit break, bulk file, overdraft, card limit or closure request | on |

Alerts always appear in the online banking inbox and are also sent by email and/or SMS when the
customer has switched that on (default: email on, SMS off). The alert job reads new ledger rows, card
authorisations and approval decisions since its last run; on its first run it starts from the latest
rows, so history is not alerted.

## 3.19 Statements

- On screen and through `GET /api/accounts/{n}/statement`: the transactions between two dates (default the
  last 30 days), totals and closing balance.
- **Downloads** (CSV or printable page): whole days in bank time from the start date to the end date
  inclusive, up to 366 days, with opening balance, lines, total money in and out and closing balance.
  CSV text fields are quoted, and text starting with `=`, `+`, `-` or `@` is prefixed with `'` so
  spreadsheets don't treat it as a formula.

## 3.20 Reconciliation

The daily run (23:50) checks, for a business date:

| Check | Break when |
|---|---|
| `LEDGER_BALANCE` | an account's balance differs from the sum of its ledger rows (credits minus debits) |
| `GL_MOVEMENT` | the day's customer ledger movement differs from the GL 2000 movement |
| `UNPOSTED` | ledger rows from earlier days are not posted to the GL |
| `CARD_AUTH_AGED` | a card authorisation is holding funds past its expiry |
| `TILL` | a till closed with a variance, or was never closed |

Re-running a date replaces its open breaks; resolved breaks (with a note) are kept. At most 500 breaks
are stored per check.

## 3.21 Staff users

- Staff can be configured on the server (`SecurityConfig`: `admin`, `teller1`, `teller2`) or managed in
  the application (`STAFF_USER`).
- Roles: `TELLER`; `SUPERVISOR` (also has teller access); `ADMIN` (also has teller access).
- New and reset users get a temporary password shown once to the admin and must choose their own at
  first login (at least 10 characters with letters and digits). Five wrong passwords lock the account;
  an admin unlocks it. Admins can also disable users and change role and limit. Admins cannot change
  their own status.

## 3.22 Reports

Finance and risk reports (ADMIN), each for an "as of" date and downloadable as CSV:

| Report | Content |
|---|---|
| Trial balance | GL debits, credits and net per GL account up to the date; whether it balances |
| Liquidity summary | deposits and overdrawn balances by product, funds on hold, term deposits maturing in 0-30 / 31-90 / 91-365 / 365+ days, loan instalments due in the next 30 days |
| Loan arrears ageing | overdue instalments of active loans in 1-30 / 31-60 / 61-90 / 90+ days: loans, instalments, amount outstanding |
| Dormant and unclaimed | dormant accounts with balance and last activity; those dormant 5 years or more with a balance are marked unclaimed |

## 3.23 Audit

Significant actions write `AUDIT_LOG` rows (action, entity type and id, user, details, timestamp) in
their own transaction: account lifecycle, cash, payments, approvals submitted/approved/rejected, holds,
cards, KYC, loans, deposits, staff user changes and more. Admins read them at `/admin/audit` and
`/api/admin/audit`. Housekeeping (Sundays 03:00) is in place but deletion is disabled.

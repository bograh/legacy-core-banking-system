# 6. Web screens

Log in at `/login` (form login). Everyone lands on `/dashboard`. The header shows the links for your
roles. Every form posts with a CSRF token; results appear as a green (done) or red (refused) message at
the top of the page.

## Customer (online banking)

| Path | Page | What you can do |
|---|---|---|
| `/dashboard` | Dashboard | your accounts with balances, loans, term deposits and cards |
| `/accounts/{n}` | Account | balance, holds, available balance, overdraft or interest rate, recent transactions; view a statement for dates; download a statement as CSV or a printable page (whole days, bank time, up to a year) |
| `/accounts/{n}/statement` | Statement | lines, totals and closing balance for the chosen dates |
| `/payments` | Payments | pay a payee from one of your active accounts; your payment history with status and returns. Payments of 5,000.00 or more wait for the bank. |
| `/payees` | Payees | add, edit and delete payees. New payees show "up to 500.00 until ..." for 24 hours. A payee with an active standing order can't be deleted. |
| `/standing-orders` | Standing orders | set up (to a payee or an HPB account), change amount, day and end date, pause, resume, cancel; monthly total |
| `/cards` | Cards | activate a new card, freeze and unfreeze, switch online purchases on or off, travel notice, report lost or stolen |
| `/loans` | Loans | your loans; apply for a loan, with "See repayments" to preview the monthly instalment and total interest |
| `/loans/{n}` | Loan | details and schedule; make a payment; payoff quote for a date and "Pay off today" |
| `/deposits` | Term deposits | your deposits with interest at maturity; maturity instruction (renew or pay out, payout account); the amount an early break would pay and "Ask to break early"; open a new deposit |
| `/bulk-payments` | Bulk payments | upload a CSV payment file from an account; list of your files |
| `/bulk-payments/{ref}` | Bulk file | lines with status and payment references; Retry when the file stopped |
| `/messages` | Messages | alerts inbox; alert settings (email, SMS, thresholds, card declines, decisions) |

Customer pages refuse staff logins where they only make sense for a customer (payees, payments,
standing orders, cards, messages).

## Teller and branch staff

| Path | Page | What you can do |
|---|---|---|
| `/teller` | Teller home | your till status; pending approvals count; find an account; cash deposit, cash withdrawal (5,000.00 or more goes to approval), transfer, reversal request |
| `/teller/till` | Till | open your till with counted cash, vault transfers in and out, close with declared cash and see the variance; all tills today (ADMIN) |
| `/teller/customers` | Customers | search customers by name or number; link to each customer |
| `/teller/customers/new` | Onboarding | new customer, optionally with an account to open; KYC goes to the approval queue |
| `/teller/customers/{id}` | Customer | details, KYC status and resubmission, accounts, cards, loans, term deposits (with "Break early"); open a further account (verified customers) |
| `/teller/accounts?q=` | Find account | jumps to the account screen |
| `/teller/accounts/{n}` | Account servicing | status, balances, link to transactions and statements; freeze, request unfreeze, request closure, request reactivation (dormant, ID seen); overdraft change request; place holds and release them (legal holds go to approval); unpaid fees with Waive; cards on the account: issue, block, unblock, change limit; requests awaiting approval; recent transactions |
| `/teller/approvals` | Approvals | pending requests with Approve / Reject and a comment; recent decisions. You can't approve your own requests or above your limit. |
| `/teller/loans` | Loans | loans by status (APPLIED first; newest 200) |
| `/teller/loans/{n}` | Loan | schedule, payment on the customer's behalf, payoff quote and payoff |
| `/teller/cheques` | Cheques | pay in a cheque (shows the funds-available date); recent cheques; enter a return; "Run clearing now" (ADMIN) |
| `/bulk-payments` | Bulk payments | all recent files (view only; approve them in Approvals) |
| `/staff/password` | Change password | required at first login for staff users with a temporary password |

## Back office (ADMIN)

| Path | Page | What you can do |
|---|---|---|
| `/admin/audit` | Audit | latest audit entries and interest runs |
| `/admin/aml` | AML alerts | review alerts (clear or escalate), "Open case" to add an alert to a case |
| `/admin/aml/cases` | AML cases | all cases with status and outcome |
| `/admin/aml/cases/{id}` | Case | alerts and notes; assign an investigator, add a note, close with a reason, request a SAR |
| `/admin/eod` | End of day | run end of day now, recent runs, trial balance and deposits reconciliation |
| `/admin/recon` | Reconciliation | run for today, recent runs, open breaks, resolve a break with a note |
| `/admin/staff` | Staff users | create users (temporary password shown once), edit role and approval limit, disable / enable / unlock, reset password |
| `/admin/reports` | Reports | trial balance, liquidity, loan arrears ageing, dormant and unclaimed balances, as of a date; download as CSV |

## Typical journeys

**Onboarding a customer:** teller A creates the customer at `/teller/customers/new` (optionally asking
for a savings account with an opening deposit) → teller B approves the `KYC_VERIFICATION` request in
`/teller/approvals` → the customer is VERIFIED and the account is opened.

**A large payment:** the customer pays 7,500.00 at `/payments` → the page says it is waiting for the
bank → a teller approves the `LARGE_PAYMENT` request → the account is debited and the payment goes to
clearing → the customer gets a "decision" alert in `/messages`.

**A payroll file:** the business customer uploads at `/bulk-payments` → a member of staff whose limit
covers the total approves the `BULK_PAYMENT` request → within two minutes the bulk job pays the lines →
if it stops for lack of funds, the customer funds the account and presses Retry.

**A bounced cheque:** the teller pays in the cheque at `/teller/cheques` and gives the customer the
funds-available date → the morning clearing job releases the hold, or applies the return (debit plus
15.00 fee).

**An AML escalation:** compliance opens a case from an alert at `/admin/aml` → assigns and investigates
with notes → requests a SAR → the MLRO (another ADMIN) approves it in `/teller/approvals` → the case is
`SAR_FILED` with a SAR reference.

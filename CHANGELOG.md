# Changelog

## 4.10.0 (unreleased)
- Online banking: payees (edit in place; 24-hour limit of 500.00 for new payees), payments, standing
  orders (change, pause, resume) (CBS-2491, FR-2026-15).
- Card self-service: freeze, lost/stolen with replacement, online purchases on/off, travel notice;
  statement downloads (CSV, printable) (CBS-2494).
- Loans: repayments preview, online application, early payoff quote and payoff; teller loan screens.
  Term deposits: open online, maturity instruction, early break through approval (CBS-2497).
- Fee arrears instead of forced overdrafts; dormant accounts and reactivation (CBS-2502, CMP-2026-11).
- Cheque deposits with clearing holds and returns (CBS-2506).
- Bulk and payroll payments (CBS-2511).
- AML case management and SAR approval; customer alerts and inbox (CBS-2515, CMP-2026-14).
- Staff user administration, lockout, approval limits by role and user (CBS-2519, IA-2026-04).
- Finance and risk reports with CSV export (CBS-2523).

## 4.9.0 (2026-11-09)
- Account servicing screen: freeze, unfreeze and closure, overdraft requests, holds and cards per
  account. Unfreeze, closure and legal hold release go through maker-checker (CBS-2463, BO-2026-31).
- KYC verification by a second officer; customer screen (CBS-2468, CMP-2026-09).
- External payments of 5,000.00 or more held for approval; card limit increases need approval
  (CBS-2474, FR-2026-12).

## 4.8.0 (2026-09-29)
- Business-day calendar (bank holidays), branch and clearing cut-offs, value dates on ledger entries
  and external payments (CBS-2410).
- Daily reconciliation with break management (CBS-2430).
- Card authorisation holds and clearing settlement; unsettled authorisations expire after 7 days (CBS-2421).
- Teller tills: open, cash in/out, vault transfers, close and variance to GL 5900 (CBS-2398).
- Transaction reversals with maker-checker (CBS-2415, IA-2025-14).

## 4.7.1 (2026-06-18)
- Statement page: date pickers on the account page.
- Upgraded mysql-connector.

## 4.7.0 (2025-11-04)
- Teller remarks captured on deposits and withdrawals (compliance request COMP-88).
- Overdraft notification hook.

## 4.6.0 (2024-09-12)
- Customer KYC status on the customer record; account opening requires VERIFIED.

## 4.5.4 (2023-10-05)
- End-of-day GL posting, trial balance and daily deposits reconciliation (CBS-2077). Replaces
  Finance's reconciliation spreadsheet.

## 4.5.2 (2023-03-02)
- Admin endpoint to list interest runs.

## 4.5.0 (2022-08-15)
- External payments via the clearing simulator, saved beneficiaries and standing orders (CBS-2010).
- Atlas Logistics onboarding: higher overdraft limits for corporate current accounts.

## 4.4.3 (2021-12-14)
- **Security:** Log4j2 upgraded to 2.17.x (CVE-2021-44228, CVE-2021-45046).

## 4.4.2 (2021-09-06)
- Maker-checker approvals for large withdrawals, overdraft limit changes and loans (IA-2021-07).
- AML cash alerts (large cash, structuring) with review queue.

## 4.4.0 (2021-05-20)
- Back-office audit page (JSP).
- Monthly maintenance and excess-transaction fees on current accounts (CBS-1932).
- MySQL profile updated to MySQL 5.7 dialect.

## 4.3.2 (2021-01-18)
- Debit cards: issue, activate, block, daily limits, card network authorisation endpoint (CBS-1820).

## 4.3.0 (2020-10-01)
- Email notifications switched off; notification microservice consumes the audit table.
- Scheduling pool configuration.

## 4.1.0 (2020-05-04)
- Instalment loans with amortisation schedule, repayments and arrears (CBS-1755). Launched with the
  SME relief product.

## 4.0.0 (2020-02-10)
- Spring Boot 2.3 upgrade (from 1.5).
- Account and customer REST API under `/api`.

## 3.3.0 (2019-10-14)
- Fixed term deposits with maturity processing and early-break penalty (CBS-1610).

## 3.2.0 (2019-07-08)
- Counterparty account number stored on transfer entries (CBS-1311).
- Audit log table (CBS-1544).

## 3.1.0 (2019-02-25)
- Teller screens (deposit, withdrawal, transfer) and customer onboarding (CBS-1402). Replaces the
  Swing teller client.

## 3.0.0 (2018-11-19)
- Moved from WebSphere to Spring Boot 1.5 (CBS-1020); Quartz replaced with `@Scheduled`.
- PDF statements (iText) removed.

## 2.4.0 (2018-01-15)
- Monthly interest posting for savings accounts.

## 2.1.0 (2017-09-18)
- Account holds for garnishee orders and manual branch holds (CBS-530).

## 2.0.0 (2017-04-03)
- Internal transfers.

## 1.0.0 (2016-05-02)
- Initial release: customers, accounts, teller deposits and withdrawals.

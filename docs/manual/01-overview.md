# 1. Overview

## What CBS is

CBS is the core banking back end of **Harbor Point Bank (HPB)**, a US retail and small-business bank.
It keeps the bank's customer and account records and its transaction ledger, and runs the processes
around them: cash at the branch, transfers and payments, cards, lending, deposits, fees and interest,
end-of-day accounting, compliance controls and customer self-service.

It is a single Spring Boot application (a WAR) that serves:

- a **REST API** (`/api/**`) used by the mobile app, partner integrations, the card network and
  support tools;
- **JSP web pages** for three audiences: customers (online banking), branch staff (teller workstation)
  and back office (compliance, finance, administration);
- **scheduled jobs** that run inside the same process (interest, fees, clearing, end of day...).

## Who uses it

| Audience | Role(s) | Typical tasks |
|---|---|---|
| Retail and business customers | `CUSTOMER` | see accounts and statements, pay payees, standing orders, bulk files, manage cards, apply for loans, open term deposits, read alerts |
| Tellers and branch staff | `TELLER` | cash deposits and withdrawals, transfers, onboarding and KYC, account servicing, cheques, loans, approvals within their limit, tills |
| Supervisors | `TELLER` + `SUPERVISOR` | as tellers, with a higher approval limit |
| Back office: compliance, finance, administrators | `ADMIN` (+ `TELLER`) | AML alerts and cases, SAR approval (MLRO), end of day, reconciliation, reports, audit, staff users, interest runs |
| Card network | `NETWORK` | card authorisations and settlement files |

## Capabilities by area

| Area | What the system does |
|---|---|
| Customers and KYC | onboarding, KYC verification by a second officer, customer search and profile |
| Accounts | savings and current accounts, overdrafts, freeze/unfreeze, closure, dormancy and reactivation, holds |
| Ledger and accounting | append-only transaction ledger with value dates, general ledger posting at end of day, trial balance, daily reconciliation, reversals |
| Cash and branch | teller deposits and withdrawals, teller tills with variance accounting, cheque deposits and returns |
| Payments | internal transfers, payees (beneficiaries) with a new-payee limit, external payments through a clearing simulator, standing orders, bulk and payroll files |
| Cards | debit card issue and activation, limits, authorisation and settlement via the card network, holds, cardholder self-service |
| Lending | instalment loans: products, application, approval, disbursement, schedule, repayments, arrears, early payoff |
| Deposits | term deposits: rate card, opening, maturity with renewal or payout, early break |
| Fees and interest | overdraft fees, monthly maintenance and per-item fees, fee arrears, external and bulk payment fees, month-end savings interest |
| Controls | maker-checker approvals for 15 kinds of request, approval limits, audit log, AML alerts and cases, SARs |
| Self-service and alerts | online banking pages, statement downloads, alerts inbox with email/SMS preferences |
| Administration and reporting | staff users, bank holiday calendar, finance and risk reports |

## Release history

The detail is in [CHANGELOG.md](../../CHANGELOG.md). Highlights:

| Version | Date | Main changes |
|---|---|---|
| 2.x-3.x | 2017-2020 | accounts, transfers, holds, interest, statements, audit (JSP back office) |
| 4.1 | 2020-05 | instalment loans |
| 4.3 | 2020-10 / 2021-01 | email switched off in favour of the notification microservice; debit cards |
| 4.4 | 2021 | maker-checker approvals (IA-2021-07), AML alerts, monthly fees, Log4j fix |
| 4.5 | 2022-2023 | external payments, beneficiaries, standing orders; end-of-day GL posting |
| 4.6-4.7 | 2024-2026 | KYC status on customers, teller remarks, statement date pickers |
| 4.8 | 2026-09-29 | business calendar and value dates, reconciliation, card settlement, tills, reversals |
| 4.9 | 2026-11 (UAT) | account servicing and customer screens; approvals for unfreeze, closure, legal holds, KYC, large payments, card limits |
| 4.10 | SIT | online banking, card self-service, statement downloads, loan and deposit self-service, fee arrears, dormancy, cheques, bulk payments, AML cases, customer alerts, staff users and approval limits, reports |

## Environments

| Environment | Database | Version | Notes |
|---|---|---|---|
| Developer laptop (default profile) | H2 in memory, seeded from `data.sql` | `main` | reset on every restart |
| Local MySQL (`mysql` profile) | MySQL 5.7 in Docker | `main` | data persists; see [Operations](10-operations.md) |
| UAT (`uat` profile) | H2 file, production-sized dataset | 4.9.0 | see [UAT runbook](../ops/uat-runbook.md) |
| SIT | n/a in this repository | 4.10.0-SNAPSHOT | tickets in `docs/issues` |
| Production | MySQL 5.7 | 4.8.0 | schema owned by the DBA team |

## Glossary

| Term | Meaning |
|---|---|
| Available balance | book balance minus active holds |
| Spending power | available balance plus the unused arranged overdraft (current accounts) |
| Value date | the business day an entry counts from (after the cut-off it is the next business day) |
| Maker-checker / four eyes | an operation requested by one person and executed only after a second person approves |
| Hold | an amount reserved on an account (legal, manual, card authorisation, uncleared cheque) |
| Clearing | the interbank exchange that settles external payments and cheques (simulated here) |
| Payee / beneficiary | a saved destination account at another bank |
| Dormant | an account with no customer activity for 12 months; frozen for payments until reactivated |
| SAR | suspicious activity report, filed with the regulator after an AML investigation |
| MLRO | money-laundering reporting officer; approves SARs |
| EOD | end of day: posting the day's ledger to the general ledger |
| GL | general ledger (the bank's own accounts, e.g. 2000 customer deposits) |

# HPB Core Banking System: Manual

The full documentation for the Harbor Point Bank Core Banking System (CBS), as of **4.10.0-SNAPSHOT**
(SIT build of 2026-11-13; 4.9.0 is the release in UAT, 4.8.0 is in production).

The top-level [README](../../README.md) is the quick start. This manual is the reference.

| # | Document | For | Covers |
|---|---|---|---|
| 1 | [Overview](01-overview.md) | everyone | what the system does, who uses it, release history |
| 2 | [Architecture](02-architecture.md) | developers, architects | stack, layers, packages, request flow, transactions, integrations |
| 3 | [Business rules](03-business-rules.md) | developers, BAs, testers | every product and process: accounts, ledger, payments, cards, loans, approvals, AML... |
| 4 | [Data model](04-data-model.md) | developers, DBAs | tables, columns, relationships, status values, GL chart |
| 5 | [REST API](05-rest-api.md) | integrators, testers | every endpoint, who may call it, request and response shapes |
| 6 | [Web screens](06-web-screens.md) | users, testers | customer, teller and back-office pages |
| 7 | [Batch jobs](07-batch-jobs.md) | operations, developers | scheduled jobs, what they change, how to run them by hand |
| 8 | [Security](08-security.md) | developers, auditors | users, roles, URL rules, CSRF, staff accounts, approval limits |
| 9 | [Configuration](09-configuration.md) | operations, developers | every property and profile |
| 10 | [Operations](10-operations.md) | operations, developers | build, run, databases, upgrades, logs, troubleshooting |
| 11 | [Development guide](11-development.md) | developers | project layout, conventions, testing, branching and releases |

Related documents elsewhere in the repository:

- [docs/ops/uat-runbook.md](../ops/uat-runbook.md): the UAT environment and its volume dataset.
- [docs/issues/](../issues/README.md): open tickets from production, UAT and SIT.
- [docs/rca-template.md](../rca-template.md): template for root-cause analyses.
- [docs/migration-roadmap.md](../migration-roadmap.md): proposed modernisation (not started).
- [CHANGELOG.md](../../CHANGELOG.md): what changed in each release.

## Conventions used in this manual

- Money amounts are shown with two decimals (`5,000.00`). All amounts are US dollars.
- "Bank time" means the bank's business time zone, `America/New_York` (`cbs.bank.zone`).
- Role names are the Spring Security roles: `CUSTOMER`, `TELLER`, `SUPERVISOR`, `ADMIN`, `NETWORK`.
- Ticket numbers (`CBS-nnnn`) are change requests or defects in the bank's tracker; audit and compliance
  references (`IA-`, `CMP-`, `FR-`) are the findings or requirements behind a change.

# 7. Batch jobs

All jobs are Spring `@Scheduled` methods in `com.hpb.cbs.batch`, running inside the application on a
pool of `spring.task.scheduling.pool.size` (4) threads named `cbs-job-*`. Cron expressions are in the
server's time zone unless stated; change them in `application.properties`. Each job catches and logs
its own exceptions.

| Job class | Default schedule | Property | What it does |
|---|---|---|---|
| `InterestScheduler` | 00:05 on the 1st | `cbs.interest.cron` | month-end savings interest for the previous month (`InterestService.runMonthlyInterest`); one `INTEREST_RUN` per period |
| `MonthlyFeeJob` | 00:15 on the 1st | `cbs.fees.cron` | maintenance and excess-transaction fees on active current accounts; unpaid parts become fee arrears |
| `TermDepositMaturityJob` | 01:00 daily | `cbs.td.maturity.cron` | pays out (or renews) deposits maturing today |
| `CardAuthExpiryJob` | 01:30 daily | `cbs.cards.auth-expiry.cron` | expires card authorisations older than `cbs.cards.auth-hold-days` and releases their holds |
| `LoanArrearsJob` | 02:00 daily | `cbs.loans.arrears.cron` | marks past-due instalments OVERDUE and charges the late fee once |
| `DormancyCheckJob` | 02:30 daily | `cbs.dormancy.cron` | flags inactive accounts DORMANT (if `cbs.dormancy.flag-accounts`), then logs account counts |
| `AuditHousekeepingJob` | 03:00 Sundays | `cbs.audit.housekeeping.cron` | placeholder; deletion of old audit rows is disabled |
| `StandingOrderJob` | 06:00 daily | `cbs.standing-orders.cron` | executes standing orders due today or earlier |
| `ChequeClearingJob` | 07:00 daily | `cbs.cheques.cron` | applies cheque returns, then clears due cheques and releases their holds |
| `ClearingJob` | every 2 minutes | `cbs.clearing.cron` | clearing simulator for external payments: PENDING → SENT → SETTLED or RETURNED |
| `BulkPaymentJob` | every 2 minutes (at :30 s) | `cbs.bulk.cron` | pays approved bulk files line by line |
| `CustomerAlertJob` | every minute (at :15 s) | `cbs.alerts.cron` | reads new ledger rows, card declines and approval decisions and writes customer alerts |
| `FeeArrearsJob` | every 30 minutes | `cbs.fees.arrears.cron` | collects outstanding fee arrears from available balances |
| `EndOfDayJob` | 23:30 daily | `cbs.eod.cron` | end of day: posts unposted ledger rows to the GL |
| `ReconciliationJob` | 23:50 daily | `cbs.recon.cron` | daily reconciliation checks; writes breaks |

## Order through the day

```mermaid
gantt
    dateFormat HH:mm
    axisFormat %H:%M
    section Monthly (1st)
    Interest :00:05, 5m
    Fees     :00:15, 5m
    section Nightly
    TD maturity       :01:00, 10m
    Card auth expiry  :01:30, 10m
    Loan arrears      :02:00, 10m
    Dormancy          :02:30, 10m
    Standing orders   :06:00, 15m
    Cheque clearing   :07:00, 10m
    End of day        :23:30, 15m
    Reconciliation    :23:50, 10m
```

Throughout the day: payments clearing and bulk payments every 2 minutes, customer alerts every minute,
fee arrears every 30 minutes.

## Running jobs by hand

| Job | How |
|---|---|
| Interest | `POST /api/admin/interest/run` |
| End of day | `/admin/eod` → Run end of day now, or `POST /api/admin/eod/run?date=` |
| Reconciliation | `/admin/recon` → Run reconciliation for today, or `POST /api/admin/recon/run?date=` |
| Cheque clearing | `/teller/cheques` → Run clearing now (ADMIN) |
| Others | no endpoint: shorten the cron in configuration, e.g. `--cbs.standing-orders.cron="0 * * * * ?"` |

To stop a job in a test environment, give it a cron that won't fire soon, e.g.
`--cbs.alerts.cron="0 0 0 1 1 ?"` (1 January).

## Operational notes

- **One instance only.** There is no distributed lock; two instances on the same database run every job
  twice.
- **Partial progress:** standing orders and bulk payments commit one payment at a time, so a failure part
  way keeps what was done. Most other jobs run in one transaction.
- **First run of the alert job** sets its read position to the latest rows; nothing historic is alerted.
- **Dormancy on a copy of production data** flags every account that has had no customer activity for
  12 months the first night (about 1,000 on the UAT dataset).
- **End of day** also catches up earlier unposted days, so after an outage it may take longer.

package com.hpb.cbs.service;

import com.hpb.cbs.entity.Account;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Management and regulatory reports for Finance and Risk (CBS-2523): trial balance, liquidity,
 * loan arrears ageing and dormant / unclaimed balances. Aggregates run in the database; the
 * production ledger is 1.4M rows.
 *
 * Every report is a list of rows with the same keys so the page and the CSV export share it.
 *
 * @author mthompson
 * @since 4.10
 */
@Service
@Transactional(readOnly = true)
public class ReportService {

    /** dormant this long: report to the state as unclaimed property */
    public static final int ESCHEAT_YEARS = 5;

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @SuppressWarnings("unchecked")
    public Map<String, Object> trialBalance(LocalDate asOf) {
        Map<String, Object> tb = generalLedgerService.trialBalance(asOf);
        Map<String, Object> r = report("Trial balance as of " + asOf, Arrays.asList("glCode", "name", "debit", "credit", "net"));
        ((List<Map<String, Object>>) r.get("rows")).addAll((List<Map<String, Object>>) tb.get("accounts"));
        r.put("totals", row("glCode", "Total", "name", tb.get("balanced").equals(Boolean.TRUE) ? "balanced" : "NOT BALANCED",
                "debit", tb.get("totalDebits"), "credit", tb.get("totalCredits"),
                "net", ((BigDecimal) tb.get("totalDebits")).subtract((BigDecimal) tb.get("totalCredits"))));
        return r;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> liquidity(LocalDate asOf) {
        Map<String, Object> r = report("Liquidity summary as of " + asOf, Arrays.asList("line", "count", "amount"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) r.get("rows");
        for (Object[] o : (List<Object[]>) em.createNativeQuery(
                "SELECT ACCOUNT_TYPE, COUNT(*), COALESCE(SUM(CASE WHEN BALANCE > 0 THEN BALANCE ELSE 0 END), 0), "
                        + "COALESCE(SUM(CASE WHEN BALANCE < 0 THEN BALANCE ELSE 0 END), 0) "
                        + "FROM ACCOUNT WHERE STATUS <> 'CLOSED' GROUP BY ACCOUNT_TYPE ORDER BY ACCOUNT_TYPE").getResultList()) {
            rows.add(row("line", o[0] + " deposits", "count", number(o[1]), "amount", money(o[2])));
            rows.add(row("line", o[0] + " overdrawn", "count", null, "amount", money(o[3])));
        }
        Object[] holds = (Object[]) em.createNativeQuery("SELECT COUNT(*), COALESCE(SUM(AMOUNT), 0) FROM ACCOUNT_HOLD "
                + "WHERE STATUS = 'ACTIVE' AND (EXPIRY_DATE IS NULL OR EXPIRY_DATE >= CURRENT_DATE)").getSingleResult();
        rows.add(row("line", "Funds on hold", "count", number(holds[0]), "amount", money(holds[1])));

        long[] tdCount = new long[4];
        BigDecimal[] tdAmount = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        for (Object[] o : (List<Object[]>) em.createQuery(
                "select td.maturityDate, td.principal from TermDeposit td where td.status = 'ACTIVE'").getResultList()) {
            long days = ChronoUnit.DAYS.between(asOf, toLocalDate((Date) o[0]));
            int b = days <= 30 ? 0 : days <= 90 ? 1 : days <= 365 ? 2 : 3;
            tdCount[b]++;
            tdAmount[b] = tdAmount[b].add((BigDecimal) o[1]);
        }
        String[] labels = {"Term deposits maturing in 0-30 days", "Term deposits maturing in 31-90 days",
                "Term deposits maturing in 91-365 days", "Term deposits maturing after a year"};
        for (int i = 0; i < 4; i++) {
            rows.add(row("line", labels[i], "count", tdCount[i], "amount", tdAmount[i]));
        }
        Object[] inflow = (Object[]) em.createQuery("select count(i), coalesce(sum(i.totalDue), 0) from LoanInstallment i "
                + "where i.status = 'PENDING' and i.dueDate >= :from and i.dueDate <= :to")
                .setParameter("from", asOf).setParameter("to", asOf.plusDays(30)).getSingleResult();
        rows.add(row("line", "Loan instalments due in the next 30 days", "count", number(inflow[0]), "amount", money(inflow[1])));
        return r;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> arrearsAgeing(LocalDate asOf) {
        Map<String, Object> r = report("Loan arrears ageing as of " + asOf,
                Arrays.asList("bucket", "loans", "instalments", "outstanding"));
        String[] labels = {"1-30 days", "31-60 days", "61-90 days", "over 90 days"};
        long[] instalments = new long[4];
        List<List<String>> loans = new ArrayList<List<String>>();
        BigDecimal[] amount = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
        for (int i = 0; i < 4; i++) {
            loans.add(new ArrayList<String>());
        }
        for (Object[] o : (List<Object[]>) em.createQuery("select i.loan.loanNumber, i.dueDate, i.totalDue, i.lateFee, i.paidAmount "
                + "from LoanInstallment i where i.status <> 'PAID' and i.dueDate < :asOf and i.loan.status = 'ACTIVE'")
                .setParameter("asOf", asOf).getResultList()) {
            long days = ChronoUnit.DAYS.between((LocalDate) o[1], asOf);
            int b = days <= 30 ? 0 : days <= 60 ? 1 : days <= 90 ? 2 : 3;
            instalments[b]++;
            BigDecimal due = ((BigDecimal) o[2]).add(o[3] == null ? BigDecimal.ZERO : (BigDecimal) o[3])
                    .subtract(o[4] == null ? BigDecimal.ZERO : (BigDecimal) o[4]);
            amount[b] = amount[b].add(due);
            if (!loans.get(b).contains((String) o[0])) {
                loans.get(b).add((String) o[0]);
            }
        }
        List<Map<String, Object>> rows = (List<Map<String, Object>>) r.get("rows");
        long totalInst = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < 4; i++) {
            rows.add(row("bucket", labels[i], "loans", loans.get(i).size(), "instalments", instalments[i], "outstanding", amount[i]));
            totalInst += instalments[i];
            total = total.add(amount[i]);
        }
        r.put("totals", row("bucket", "Total", "loans", null, "instalments", totalInst, "outstanding", total));
        return r;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> dormantBalances(LocalDate asOf) {
        Map<String, Object> r = report("Dormant accounts and unclaimed balances as of " + asOf,
                Arrays.asList("accountNumber", "customer", "type", "balance", "lastActivity", "yearsDormant", "unclaimed"));
        List<Map<String, Object>> rows = (List<Map<String, Object>>) r.get("rows");
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal unclaimed = BigDecimal.ZERO;
        for (Object[] o : (List<Object[]>) em.createNativeQuery("SELECT a.ACCOUNT_NUMBER, c.FIRST_NAME, c.LAST_NAME, "
                + "a.ACCOUNT_TYPE, a.BALANCE, MAX(t.CREATED_AT) FROM ACCOUNT a LEFT JOIN CUSTOMER c ON c.ID = a.CUSTOMER_ID "
                + "LEFT JOIN ACCT_TXN t ON t.ACCOUNT_ID = a.ID WHERE a.STATUS = '" + Account.STATUS_DORMANT + "' "
                + "GROUP BY a.ID, a.ACCOUNT_NUMBER, c.FIRST_NAME, c.LAST_NAME, a.ACCOUNT_TYPE, a.BALANCE "
                + "ORDER BY a.BALANCE DESC").getResultList()) {
            LocalDate last = o[5] == null ? null : toLocalDate((Date) o[5]);
            long years = last == null ? 0 : ChronoUnit.YEARS.between(last, asOf);
            BigDecimal balance = money(o[4]);
            boolean escheat = years >= ESCHEAT_YEARS && balance.signum() > 0;
            rows.add(row("accountNumber", o[0], "customer", (o[1] == null ? "" : o[1]) + (o[2] == null ? "" : " " + o[2]),
                    "type", o[3], "balance", balance, "lastActivity", last, "yearsDormant", years, "unclaimed", escheat ? "yes" : ""));
            total = total.add(balance);
            if (escheat) {
                unclaimed = unclaimed.add(balance);
            }
        }
        r.put("totals", row("accountNumber", "Total", "customer", rows.size() + " accounts", "type", null, "balance", total,
                "lastActivity", null, "yearsDormant", null, "unclaimed", unclaimed));
        return r;
    }

    public String toCsv(Map<String, Object> report) {
        @SuppressWarnings("unchecked") List<String> columns = (List<String>) report.get("columns");
        @SuppressWarnings("unchecked") List<Map<String, Object>> rows = (List<Map<String, Object>>) report.get("rows");
        StringBuilder sb = new StringBuilder();
        sb.append(StatementExportService.cell((String) report.get("title"))).append("\r\n");
        sb.append(String.join(",", columns)).append("\r\n");
        List<Map<String, Object>> all = new ArrayList<Map<String, Object>>(rows);
        if (report.get("totals") != null) {
            @SuppressWarnings("unchecked") Map<String, Object> totals = (Map<String, Object>) report.get("totals");
            all.add(totals);
        }
        for (Map<String, Object> row : all) {
            List<String> cells = new ArrayList<String>();
            for (String c : columns) {
                Object v = row.get(c);
                cells.add(v == null ? "" : v instanceof Number ? v.toString() : StatementExportService.cell(v.toString()));
            }
            sb.append(String.join(",", cells)).append("\r\n");
        }
        return sb.toString();
    }

    private static Map<String, Object> report(String title, List<String> columns) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("title", title);
        r.put("columns", columns);
        r.put("rows", new ArrayList<Map<String, Object>>());
        return r;
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    private static BigDecimal money(Object o) {
        return o == null ? BigDecimal.ZERO : new BigDecimal(o.toString()).setScale(2, BigDecimal.ROUND_HALF_UP);
    }

    private static Long number(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    private static LocalDate toLocalDate(Date d) {
        return d instanceof java.sql.Date ? ((java.sql.Date) d).toLocalDate()
                : d.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dao.LoanInstallmentDao;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
public class ReportServiceTest {

    @Autowired
    private ReportService reportService;

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanInstallmentDao installmentDao;

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> rows(Map<String, Object> report) {
        return (List<Map<String, Object>>) report.get("rows");
    }

    @Test
    public void liquidityShowsDepositsByType() {
        List<Map<String, Object>> rows = rows(reportService.liquidity(LocalDate.now()));
        assertEquals("CURRENT deposits", rows.get(0).get("line"));
        assertEquals("SAVINGS deposits", rows.get(2).get("line"));
        assertTrue(((BigDecimal) rows.get(2).get("amount")).signum() > 0);
    }

    @Test
    public void overdueInstalmentAppearsInItsBucket() {
        Loan loan = loanService.approveAndDisburse("LN20261107", "teller2");
        LoanInstallment first = loanService.schedule(loan).get(0);
        first.setDueDate(LocalDate.now().minusDays(45));
        installmentDao.save(first);
        List<Map<String, Object>> rows = rows(reportService.arrearsAgeing(LocalDate.now()));
        assertEquals(1, rows.get(1).get("loans"));
        assertEquals(first.getAmountOutstanding(), rows.get(1).get("outstanding"));
    }

    @Test
    public void csvHasHeaderAndTotals() {
        String csv = reportService.toCsv(reportService.arrearsAgeing(LocalDate.now()));
        assertTrue(csv.contains("bucket,loans,instalments,outstanding"));
        assertTrue(csv.contains("\"Total\""));
    }

    @Test
    public void trialBalanceIsBalanced() {
        Map<String, Object> tb = reportService.trialBalance(LocalDate.now());
        @SuppressWarnings("unchecked") Map<String, Object> totals = (Map<String, Object>) tb.get("totals");
        assertEquals(0, ((BigDecimal) totals.get("net")).signum());
    }
}

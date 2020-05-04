package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.LoanApplicationRequest;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import com.hpb.cbs.exception.BankingException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class LoanServiceTest {

    @Autowired
    private LoanService loanService;

    @Autowired
    private AccountDao accountDao;

    private Loan applyPersonal(String amount, int months) {
        LoanApplicationRequest req = new LoanApplicationRequest();
        req.setProductCode("PERSONAL");
        req.setAccountNumber("1002003001");
        req.setAmount(new BigDecimal(amount));
        req.setTermMonths(months);
        req.setPurpose("Kitchen renovation");
        return loanService.apply(req);
    }

    @Test
    public void installmentFormula() {
        assertEquals(new BigDecimal("1068.99"),
                LoanService.calculateInstallment(new BigDecimal("12000.00"), new BigDecimal("0.1250"), 12));
    }

    @Test
    public void zeroRateInstallment() {
        assertEquals(new BigDecimal("100.00"),
                LoanService.calculateInstallment(new BigDecimal("1200.00"), BigDecimal.ZERO, 12));
    }

    @Test
    public void applicationIsPendingUntilApproved() {
        Loan loan = applyPersonal("5000.00", 12);
        assertEquals(Loan.STATUS_APPLIED, loan.getStatus());
        assertEquals(new BigDecimal("445.41"), loan.getMonthlyInstallment());
        assertEquals(new BigDecimal("5250.00"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test(expected = BankingException.class)
    public void amountAboveProductMaximumRejected() {
        applyPersonal("60000.00", 12);
    }

    @Test(expected = BankingException.class)
    public void termAboveProductMaximumRejected() {
        applyPersonal("5000.00", 72);
    }

    @Test
    public void disbursementCreditsAccountAndBuildsSchedule() {
        Loan loan = applyPersonal("5000.00", 12);
        loanService.approveAndDisburse(loan.getLoanNumber(), "teller2");

        assertEquals(Loan.STATUS_ACTIVE, loan.getStatus());
        assertEquals(new BigDecimal("10250.00"), accountDao.findByAccountNumber("1002003001").getBalance());

        List<LoanInstallment> schedule = loanService.schedule(loan);
        assertEquals(12, schedule.size());
        assertEquals(new BigDecimal("52.08"), schedule.get(0).getInterestDue());
        assertEquals(new BigDecimal("393.33"), schedule.get(0).getPrincipalDue());
        assertEquals(LocalDate.now().plusMonths(1), schedule.get(0).getDueDate());
        assertEquals(LocalDate.now().plusMonths(12), schedule.get(11).getDueDate());
    }

    @Test
    public void repaymentSettlesOldestInstallmentFirst() {
        Loan loan = applyPersonal("5000.00", 12);
        loanService.approveAndDisburse(loan.getLoanNumber(), "teller2");
        loanService.repay(loan.getLoanNumber(), new BigDecimal("445.41"), null);

        List<LoanInstallment> schedule = loanService.schedule(loan);
        assertEquals(LoanInstallment.PAID, schedule.get(0).getStatus());
        assertEquals(LoanInstallment.PENDING, schedule.get(1).getStatus());
        assertEquals(new BigDecimal("4606.67"), loan.getOutstandingPrincipal());
        assertEquals(new BigDecimal("9804.59"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test
    public void partialRepaymentKeepsInstallmentOpen() {
        Loan loan = applyPersonal("5000.00", 12);
        loanService.approveAndDisburse(loan.getLoanNumber(), "teller2");
        loanService.repay(loan.getLoanNumber(), new BigDecimal("100.00"), null);

        LoanInstallment first = loanService.schedule(loan).get(0);
        assertEquals(LoanInstallment.PENDING, first.getStatus());
        assertEquals(new BigDecimal("100.00"), first.getPaidAmount());
        assertEquals(new BigDecimal("5000.00"), loan.getOutstandingPrincipal());
    }

    @Test(expected = BankingException.class)
    public void overpaymentRejected() {
        Loan loan = applyPersonal("5000.00", 12);
        loanService.approveAndDisburse(loan.getLoanNumber(), "teller2");
        loanService.repay(loan.getLoanNumber(), new BigDecimal("6000.00"), null);
    }
}

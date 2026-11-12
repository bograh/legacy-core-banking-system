package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanInstallment;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.exception.BankingException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class LendingSelfServiceTest {

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanPayoffService payoffService;

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private DepositServicingService depositServicingService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountDao accountDao;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private Loan activeLoan() {
        return loanService.approveAndDisburse("LN20261107", "teller2");
    }

    @Test
    public void previewMatchesTheInstalmentOfTheLoan() {
        Map<String, Object> p = LoanPayoffService.preview(new BigDecimal("20000"), new BigDecimal("0.1000"), 24);
        assertEquals(new BigDecimal("922.90"), p.get("monthlyInstallment"));
        assertEquals(new BigDecimal("22149.60"), p.get("totalRepayable"));
    }

    @Test
    public void quoteIncludesPrincipalAndEarlyRepaymentFee() {
        Loan loan = activeLoan();
        Map<String, Object> q = payoffService.quote(loan, LocalDate.now().plusDays(10));
        BigDecimal scheduled = BigDecimal.ZERO;
        for (LoanInstallment i : loanService.schedule(loan)) {
            scheduled = scheduled.add(i.getPrincipalDue());
        }
        assertEquals(scheduled, q.get("principal"));
        assertEquals(BigDecimal.ZERO, q.get("arrears"));
        assertEquals(new BigDecimal("200.00"), q.get("earlyRepaymentFee"));
    }

    @Test
    public void payOffClosesTheLoan() {
        Loan loan = activeLoan();
        BigDecimal before = accountDao.findByAccountNumber("1002003004").getBalance();
        Map<String, Object> q = payoffService.payOff(loan.getLoanNumber(), "1002003007");
        Loan after = loanService.findLoan(loan.getLoanNumber());
        assertEquals(Loan.STATUS_CLOSED, after.getStatus());
        assertEquals(0, after.getOutstandingPrincipal().signum());
        for (LoanInstallment i : loanService.schedule(after)) {
            assertEquals(LoanInstallment.PAID, i.getStatus());
        }
        assertEquals(before, accountDao.findByAccountNumber("1002003004").getBalance());
        assertEquals(new BigDecimal("42000.00").subtract((BigDecimal) q.get("total")),
                accountDao.findByAccountNumber("1002003007").getBalance());
    }

    @Test
    public void earlyBreakWaitsForApproval() {
        ApprovalRequest req = depositServicingService.requestBreak("TD10460391");
        assertEquals(TermDeposit.STATUS_ACTIVE, termDepositService.find("TD10460391").getStatus());
        loginAs("teller2");
        approvalService.approve(req.getId(), "Customer confirmed reduced rate");
        assertEquals(TermDeposit.STATUS_BROKEN, termDepositService.find("TD10460391").getStatus());
    }

    @Test(expected = BankingException.class)
    public void onlyOneBreakRequestAtATime() {
        depositServicingService.requestBreak("TD10460391");
        depositServicingService.requestBreak("TD10460391");
    }

    @Test
    public void maturityInstructionSwitchesToPayout() {
        TermDeposit td = termDepositService.setMaturityInstruction("TD10460391", false, "1002003002");
        assertEquals(Boolean.FALSE, td.getAutoRenew());
        assertEquals("1002003002", td.getPayoutAccount().getAccountNumber());
    }
}

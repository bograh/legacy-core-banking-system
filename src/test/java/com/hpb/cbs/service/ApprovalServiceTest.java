package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.ApprovalRequest;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class ApprovalServiceTest {

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountDao accountDao;

    private ApprovalRequest submitWithdrawal(double amount) {
        TransactionRequest tr = new TransactionRequest("1002003003", amount, "Car purchase");
        return approvalService.submit(ApprovalRequest.TYPE_LARGE_WITHDRAWAL, "1002003003",
                BigDecimal.valueOf(amount), tr, "Withdrawal " + amount);
    }

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    @Test
    public void thresholdIsInclusive() {
        assertTrue(approvalService.requiresApproval(new BigDecimal("5000.00")));
        assertFalse(approvalService.requiresApproval(new BigDecimal("4999.99")));
    }

    @Test
    public void submittedRequestDoesNotMoveMoney() {
        ApprovalRequest req = submitWithdrawal(6000.0);
        assertEquals(ApprovalRequest.PENDING, req.getStatus());
        assertEquals("teller1", req.getMakerUsername());
        assertEquals(new BigDecimal("18340.75"), accountDao.findByAccountNumber("1002003003").getBalance());
    }

    @Test(expected = BankingException.class)
    public void makerCannotApproveOwnRequest() {
        ApprovalRequest req = submitWithdrawal(6000.0);
        approvalService.approve(req.getId(), "ok");
    }

    @Test
    public void secondTellerApprovalExecutesWithdrawal() {
        ApprovalRequest req = submitWithdrawal(6000.0);
        loginAs("teller2");
        approvalService.approve(req.getId(), "ID checked");
        assertEquals(ApprovalRequest.APPROVED, req.getStatus());
        assertEquals("teller2", req.getCheckerUsername());
        assertEquals(new BigDecimal("12340.75"), accountDao.findByAccountNumber("1002003003").getBalance());
    }

    @Test
    public void rejectionLeavesBalanceUntouched() {
        ApprovalRequest req = submitWithdrawal(6000.0);
        loginAs("teller2");
        approvalService.reject(req.getId(), "Customer left");
        assertEquals(ApprovalRequest.REJECTED, req.getStatus());
        assertEquals(new BigDecimal("18340.75"), accountDao.findByAccountNumber("1002003003").getBalance());
    }

    @Test(expected = BankingException.class)
    public void cannotApproveTwice() {
        ApprovalRequest req = submitWithdrawal(6000.0);
        loginAs("teller2");
        approvalService.approve(req.getId(), null);
        approvalService.approve(req.getId(), null);
    }
}

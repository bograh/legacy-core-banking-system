package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.FeeArrears;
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
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class FeeArrearsAndDormancyTest {

    @Autowired
    private FeeArrearsService feeArrearsService;

    @Autowired
    private DormancyService dormancyService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountDao accountDao;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private Account emptyCurrentAccount() {
        OpenAccountRequest req = new OpenAccountRequest();
        req.setCustomerId(accountService.findCustomerByUsername("mgarcia").getId());
        req.setAccountType("CURRENT");
        req.setOverdraftLimit(BigDecimal.ZERO);
        return accountService.openAccount(req);
    }

    @Test
    public void unpaidFeeIsRecordedNotOverdrawn() {
        Account a = emptyCurrentAccount();
        BigDecimal charged = feeArrearsService.charge(a, new BigDecimal("12.00"), "Monthly account fee 2026-10");
        assertEquals(0, charged.signum());
        assertEquals(0, accountDao.findByAccountNumber(a.getAccountNumber()).getBalance().signum());
        List<FeeArrears> arrears = feeArrearsService.forAccount(a);
        assertEquals(1, arrears.size());
        assertEquals(new BigDecimal("12.00"), arrears.get(0).getRemaining());
    }

    @Test
    public void arrearsCollectedFromNextCredit() {
        Account a = emptyCurrentAccount();
        feeArrearsService.charge(a, new BigDecimal("12.00"), "Monthly account fee 2026-10");
        TransactionRequest dep = new TransactionRequest();
        dep.setAccountNumber(a.getAccountNumber());
        dep.setAmount(100.00);
        transactionService.deposit(dep);
        feeArrearsService.collect();
        assertEquals(FeeArrears.COLLECTED, feeArrearsService.forAccount(a).get(0).getStatus());
        assertEquals(new BigDecimal("88.00"), accountDao.findByAccountNumber(a.getAccountNumber()).getBalance());
    }

    @Test
    public void waivedArrearsAreNotCollected() {
        Account a = emptyCurrentAccount();
        feeArrearsService.charge(a, new BigDecimal("12.00"), "Monthly account fee 2026-10");
        feeArrearsService.waive(feeArrearsService.forAccount(a).get(0).getId(), "Bereavement");
        assertTrue(feeArrearsService.outstanding().isEmpty() || !feeArrearsService.outstanding().get(0).getAccount().getId().equals(a.getId()));
    }

    @Test
    public void inactiveAccountBecomesDormantAndIsReactivatedOnApproval() {
        Account a = emptyCurrentAccount();
        a.setOpenedDate(java.sql.Date.valueOf(LocalDate.now().minusYears(2)));
        accountDao.save(a);
        dormancyService.flagDormant();
        assertEquals(Account.STATUS_DORMANT, accountDao.findByAccountNumber(a.getAccountNumber()).getStatus());

        ApprovalRequest req = dormancyService.requestReactivation(a.getAccountNumber(), "Passport P7731201");
        loginAs("teller2");
        approvalService.approve(req.getId(), "ID verified");
        assertEquals(Account.STATUS_ACTIVE, accountDao.findByAccountNumber(a.getAccountNumber()).getStatus());
    }
}

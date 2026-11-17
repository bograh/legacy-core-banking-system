package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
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
import static org.junit.Assert.assertNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class AccountServicingServiceTest {

    @Autowired
    private AccountServicingService servicingService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private HoldService holdService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private CardService cardService;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private String openEmptyCurrentAccount() {
        OpenAccountRequest req = new OpenAccountRequest();
        req.setCustomerId(accountService.findCustomerByUsername("kmensah").getId());
        req.setAccountType("CURRENT");
        return accountService.openAccount(req).getAccountNumber();
    }

    @Test
    public void unfreezeTakesEffectOnlyAfterApproval() {
        accountService.freezeAccount("1002003001", "Suspected fraud");
        ApprovalRequest req = servicingService.requestUnfreeze("1002003001", "Customer verified at branch");
        assertEquals(Account.STATUS_FROZEN, accountDao.findByAccountNumber("1002003001").getStatus());

        loginAs("teller2");
        approvalService.approve(req.getId(), "ok");
        assertEquals(Account.STATUS_ACTIVE, accountDao.findByAccountNumber("1002003001").getStatus());
    }

    @Test(expected = BankingException.class)
    public void cannotRequestUnfreezeOfActiveAccount() {
        servicingService.requestUnfreeze("1002003001", "n/a");
    }

    @Test(expected = BankingException.class)
    public void onlyOneUnfreezeRequestAtATime() {
        accountService.freezeAccount("1002003001", "Suspected fraud");
        servicingService.requestUnfreeze("1002003001", "first");
        servicingService.requestUnfreeze("1002003001", "second");
    }

    @Test(expected = BankingException.class)
    public void closureNeedsZeroBalance() {
        servicingService.requestClosure("1002003001", "Customer moving abroad");
    }

    @Test(expected = BankingException.class)
    public void closureBlockedByLegalHold() {
        String number = openEmptyCurrentAccount();
        holdService.placeHold(number, new BigDecimal("100.00"), AccountHold.TYPE_LEGAL, "Court order", null);
        servicingService.requestClosure(number, "Customer request");
    }

    @Test
    public void approvedClosureClosesAccount() {
        String number = openEmptyCurrentAccount();
        ApprovalRequest req = servicingService.requestClosure(number, "Customer request");
        assertEquals(Account.STATUS_ACTIVE, accountDao.findByAccountNumber(number).getStatus());

        loginAs("teller2");
        approvalService.approve(req.getId(), "Signed closure form");
        assertEquals(Account.STATUS_CLOSED, accountDao.findByAccountNumber(number).getStatus());
    }

    @Test
    public void manualHoldReleasedDirectly() {
        AccountHold h = holdService.placeHold("1002003006", new BigDecimal("50.00"), AccountHold.TYPE_MANUAL,
                "Cheque pending", null);
        assertNull(servicingService.requestHoldRelease(h.getId(), null));
        assertEquals("RELEASED", accountHoldDao.findById(h.getId()).get().getStatus());
    }

    @Test
    public void legalHoldReleaseWaitsForApproval() {
        AccountHold h = holdService.placeHold("1002003006", new BigDecimal("50.00"), AccountHold.TYPE_LEGAL,
                "Garnishee order", null);
        ApprovalRequest req = servicingService.requestHoldRelease(h.getId(), "Order lifted by court");
        assertEquals("ACTIVE", accountHoldDao.findById(h.getId()).get().getStatus());

        loginAs("teller2");
        approvalService.approve(req.getId(), "Saw the court letter");
        assertEquals("RELEASED", accountHoldDao.findById(h.getId()).get().getStatus());
    }

    @Test
    public void cardLimitIncreaseWaitsForApproval() {
        ApprovalRequest req = servicingService.requestCardLimit("4000123412341234", new BigDecimal("2500"));
        assertEquals(new BigDecimal("1000.00"), cardService.find("4000123412341234").getDailyLimit());

        loginAs("teller2");
        approvalService.approve(req.getId(), "Customer travelling");
        assertEquals(new BigDecimal("2500.00"), cardService.find("4000123412341234").getDailyLimit());
    }

    @Test
    public void cardLimitDecreaseAppliesAtOnce() {
        assertNull(servicingService.requestCardLimit("4000123412341234", new BigDecimal("300")));
        assertEquals(new BigDecimal("300.00"), cardService.find("4000123412341234").getDailyLimit());
    }
}

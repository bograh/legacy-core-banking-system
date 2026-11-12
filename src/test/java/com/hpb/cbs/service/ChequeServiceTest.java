package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ChequeDeposit;
import com.hpb.cbs.exception.BankingException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class ChequeServiceTest {

    @Autowired
    private ChequeService chequeService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private BusinessCalendar calendar;

    private Account account() {
        return accountDao.findByAccountNumber("1002003006");
    }

    @Test
    public void depositCreditsBalanceButHoldsFunds() {
        BigDecimal powerBefore = accountService.getSpendingPower(account());
        ChequeDeposit c = chequeService.deposit("1002003006", new BigDecimal("400.00"), "021000021", "88120044", "000117");
        assertEquals(ChequeDeposit.DEPOSITED, c.getStatus());
        assertEquals(new BigDecimal("1399.99"), account().getBalance());
        assertEquals(powerBefore, accountService.getSpendingPower(account()));
        assertTrue(c.getClearDate().isAfter(calendar.today()));
    }

    @Test
    public void clearedChequeReleasesFunds() {
        ChequeDeposit c = chequeService.deposit("1002003006", new BigDecimal("400.00"), "021000021", "88120044", "000117");
        chequeService.processClearing(c.getClearDate().plusDays(7));
        assertEquals(ChequeDeposit.CLEARED, chequeService.find(c.getChequeRef()).getStatus());
        assertEquals(new BigDecimal("1399.99"), accountService.getSpendingPower(account()));
    }

    @Test
    public void unpaidChequeIsReturnedWithFee() {
        ChequeDeposit c = chequeService.deposit("1002003006", new BigDecimal("400.00"), "021000021", "55510000", "000118");
        chequeService.processClearing(calendar.today().plusDays(30));
        assertEquals(ChequeDeposit.RETURNED, chequeService.find(c.getChequeRef()).getStatus());
        assertEquals(new BigDecimal("984.99"), account().getBalance());
    }

    @Test
    public void manualReturnReversesTheCredit() {
        ChequeDeposit c = chequeService.deposit("1002003006", new BigDecimal("50.00"), "021000021", "88120044", "000119");
        chequeService.returnCheque(c.getChequeRef(), "Signature differs");
        assertEquals(new BigDecimal("984.99"), account().getBalance());
    }

    @Test(expected = BankingException.class)
    public void invalidRoutingNumberRejected() {
        chequeService.deposit("1002003006", new BigDecimal("50.00"), "123456789", "88120044", null);
    }
}

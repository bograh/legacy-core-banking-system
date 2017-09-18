package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.exception.InsufficientFundsException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class HoldServiceTest {

    @Autowired
    private HoldService holdService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountDao accountDao;

    @Test
    public void holdReducesAvailableBalance() {
        holdService.placeHold("1002003001", new BigDecimal("1000.00"), AccountHold.TYPE_MANUAL, "Disputed cheque", null);
        Account a = accountDao.findByAccountNumber("1002003001");
        assertEquals(new BigDecimal("5250.00"), a.getBalance());
        assertEquals(new BigDecimal("4250.00"), accountService.getAvailableBalance(a));
    }

    @Test
    public void seededGarnisheeOrderIsActive() {
        Account a = accountDao.findByAccountNumber("1002003007");
        assertEquals(new BigDecimal("37000.00"), accountService.getAvailableBalance(a));
    }

    @Test(expected = InsufficientFundsException.class)
    public void cashWithdrawalCannotUseHeldFunds() {
        holdService.placeHold("1002003006", new BigDecimal("900.00"), AccountHold.TYPE_LEGAL, "Court order", null);
        transactionService.withdraw(new TransactionRequest("1002003006", 200.0, null));
    }

    @Test
    public void releasedHoldFreesFunds() {
        AccountHold h = holdService.placeHold("1002003006", new BigDecimal("900.00"), AccountHold.TYPE_MANUAL, "x", null);
        holdService.release(h.getId());
        transactionService.withdraw(new TransactionRequest("1002003006", 200.0, null));
        assertEquals(new BigDecimal("799.99"), accountDao.findByAccountNumber("1002003006").getBalance());
    }
}

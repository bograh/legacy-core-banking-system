package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class TransactionServiceTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Test
    public void depositIncreasesBalance() {
        AccountTransaction t = transactionService.deposit(new TransactionRequest("1002003001", 100.0));
        assertNotNull(t.getReference());
        assertEquals(TransactionType.DEPOSIT, t.getTxnType());
        assertEquals(new BigDecimal("5350.00"), accountDao.findByAccountNumber("1002003001").getBalance());
        assertEquals(new BigDecimal("5350.00"), t.getBalanceAfter());
    }

    @Test(expected = BankingException.class)
    public void depositRejectsNegativeAmount() {
        transactionService.deposit(new TransactionRequest("1002003001", -5.0));
    }

    @Test(expected = BankingException.class)
    public void depositRejectsFrozenAccount() {
        transactionService.deposit(new TransactionRequest("1002003008", 10.0));
    }

    @Test
    public void withdrawDecreasesBalance() {
        transactionService.withdraw(new TransactionRequest("1002003002", 200.5));
        assertEquals(new BigDecimal("1000.00"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test(expected = InsufficientFundsException.class)
    public void savingsCannotGoNegative() {
        transactionService.withdraw(new TransactionRequest("1002003006", 1000.0));
    }

    @Test
    public void overdraftWithinLimitChargesFee() {
        transactionService.withdraw(new TransactionRequest("1002003004", 400.0));
        Account a = accountDao.findByAccountNumber("1002003004");
        assertEquals(new BigDecimal("-125.00"), a.getBalance());

        List<AccountTransaction> txns = transactionDao.findByAccountIdOrderByCreatedAtDesc(a.getId());
        int fees = 0;
        for (AccountTransaction t : txns) {
            if (t.getTxnType() == TransactionType.FEE) {
                fees++;
                assertEquals(new BigDecimal("35.00"), t.getAmount());
            }
        }
        assertEquals(1, fees);
    }

    @Test(expected = InsufficientFundsException.class)
    public void overdraftBeyondLimitRejected() {
        transactionService.withdraw(new TransactionRequest("1002003004", 1400.0));
    }

    @Test(expected = BankingException.class)
    public void withdrawAboveSingleLimitRejected() {
        transactionService.withdraw(new TransactionRequest("1002003007", 15000.0));
    }

    @Test
    public void historyIsNewestFirst() {
        transactionService.deposit(new TransactionRequest("1002003003", 12.5));
        assertEquals("DEPOSIT", transactionService.getHistory("1002003003", 0, 10).get(0).getType());
        assertEquals(new BigDecimal("12.50"), transactionService.getHistory("1002003003", 0, 10).get(0).getAmount());
    }
}

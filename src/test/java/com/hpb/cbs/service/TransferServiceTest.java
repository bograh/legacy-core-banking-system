package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.exception.AccountNotFoundException;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class TransferServiceTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountDao accountDao;

    @Test
    public void transferMovesFunds() {
        String ref = transferService.transfer(new TransferRequest("1002003003", "1002003001", new BigDecimal("500.00")));
        assertTrue(ref.startsWith("TRF"));
        assertEquals(new BigDecimal("17840.75"), accountDao.findByAccountNumber("1002003003").getBalance());
        assertEquals(new BigDecimal("5750.00"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test
    public void currentAccountMayUseOverdraft() {
        transferService.transfer(new TransferRequest("1002003002", "1002003001", new BigDecimal("1500.00")));
        assertEquals(new BigDecimal("-299.50"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test(expected = InsufficientFundsException.class)
    public void savingsCannotOverdraw() {
        transferService.transfer(new TransferRequest("1002003006", "1002003001", new BigDecimal("1000.00")));
    }

    @Test(expected = BankingException.class)
    public void sameAccountRejected() {
        transferService.transfer(new TransferRequest("1002003001", "1002003001", new BigDecimal("10.00")));
    }

    @Test(expected = BankingException.class)
    public void frozenAccountRejected() {
        transferService.transfer(new TransferRequest("1002003008", "1002003001", new BigDecimal("10.00")));
    }

    @Test(expected = AccountNotFoundException.class)
    public void unknownAccountRejected() {
        transferService.transfer(new TransferRequest("1002003001", "9999999999", new BigDecimal("10.00")));
    }
}

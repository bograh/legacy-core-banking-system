package com.hpb.cbs.service;

import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.TellerTill;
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
import static org.junit.Assert.assertNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller2", roles = "TELLER")
public class TillServiceTest {

    @Autowired
    private TillService tillService;

    @Autowired
    private TransactionService transactionService;

    @Test
    public void cashOperationsUpdateTheTill() {
        tillService.open("101-T02", new BigDecimal("2000.00"));
        transactionService.deposit(new TransactionRequest("1002003001", 500.0, null));
        transactionService.withdraw(new TransactionRequest("1002003003", 200.0, null));
        tillService.vaultTransfer("OUT", new BigDecimal("1000.00"), null);
        TellerTill till = tillService.currentTill();
        assertEquals(new BigDecimal("500.00"), till.getCashIn());
        assertEquals(new BigDecimal("200.00"), till.getCashOut());
        assertEquals(new BigDecimal("1300.00"), till.getExpectedCash());
    }

    @Test
    public void balancedCloseHasNoVariance() {
        tillService.open("101-T02", new BigDecimal("1500.00"));
        transactionService.deposit(new TransactionRequest("1002003001", 250.0, null));
        TellerTill closed = tillService.close(new BigDecimal("1750.00"));
        assertEquals(TellerTill.CLOSED, closed.getStatus());
        assertEquals(0, closed.getVariance().signum());
        assertNull(tillService.currentTill());
    }

    @Test
    public void shortTillRecordsVariance() {
        tillService.open("101-T02", new BigDecimal("1000.00"));
        TellerTill closed = tillService.close(new BigDecimal("980.00"));
        assertEquals(new BigDecimal("-20.00"), closed.getVariance());
    }

    @Test(expected = BankingException.class)
    public void oneOpenTillPerTeller() {
        tillService.open("101-T02", new BigDecimal("1000.00"));
        tillService.open("101-T05", new BigDecimal("1000.00"));
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ReconBreak;
import com.hpb.cbs.entity.ReconRun;
import com.hpb.cbs.exception.BankingException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
public class ReconciliationServiceTest {

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountDao accountDao;

    private List<String> ledgerBreaks() {
        List<String> accounts = new ArrayList<String>();
        for (ReconBreak b : reconciliationService.breaksFor(LocalDate.now())) {
            if (ReconBreak.LEDGER_BALANCE.equals(b.getCheckType())) {
                accounts.add(b.getItemRef());
            }
        }
        return accounts;
    }

    @Test
    public void seedAccountsReconcile() {
        ReconRun run = reconciliationService.run(LocalDate.now());
        assertEquals("COMPLETED", run.getStatus());
        assertTrue(ledgerBreaks().isEmpty());
    }

    @Test
    public void tellerAndTransferActivityReconciles() {
        transactionService.deposit(new TransactionRequest("1002003001", 120.0, null));
        transactionService.withdraw(new TransactionRequest("1002003004", 400.0, null));
        TransferRequest tr = new TransferRequest();
        tr.setFromAccount("1002003007");
        tr.setToAccount("1002003003");
        tr.setAmount(new BigDecimal("250.00"));
        transferService.transfer(tr);
        reconciliationService.run(LocalDate.now());
        assertTrue(ledgerBreaks().isEmpty());
    }

    @Test
    public void balanceChangedOutsideTheLedgerIsABreak() {
        Account a = accountDao.findByAccountNumber("1002003006");
        a.setBalance(a.getBalance().add(new BigDecimal("10.00")));
        accountDao.save(a);
        reconciliationService.run(LocalDate.now());
        assertEquals(1, ledgerBreaks().size());
        assertEquals("1002003006", ledgerBreaks().get(0));
    }

    @Test
    public void rerunReplacesOpenBreaks() {
        reconciliationService.run(LocalDate.now());
        int first = reconciliationService.breaksFor(LocalDate.now()).size();
        reconciliationService.run(LocalDate.now());
        assertEquals(first, reconciliationService.breaksFor(LocalDate.now()).size());
    }

    @Test(expected = BankingException.class)
    public void resolvingNeedsANote() {
        reconciliationService.run(LocalDate.now());
        ReconBreak b = reconciliationService.breaksFor(LocalDate.now()).get(0);
        reconciliationService.resolve(b.getId(), " ");
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.TransactionType;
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
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class ReversalServiceTest {

    @Autowired
    private ReversalService reversalService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    private ApprovalRequest request(String reference, String reason) {
        Map<String, Object> p = reversalService.prepare(reference, reason);
        return approvalService.submit(ApprovalRequest.TYPE_REVERSAL, (String) p.get("accountNumber"),
                (BigDecimal) p.get("amount"), p.get("payload"), (String) p.get("summary"));
    }

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private BigDecimal balance(String account) {
        return accountDao.findByAccountNumber(account).getBalance();
    }

    @Test
    public void approvedDepositReversalRestoresBalance() {
        AccountTransaction t = transactionService.deposit(new TransactionRequest("1002003001", 300.0, null));
        ApprovalRequest req = request(t.getReference(), "Keyed to wrong account");
        assertEquals(new BigDecimal("5550.00"), balance("1002003001"));

        loginAs("admin");
        approvalService.approve(req.getId(), "ok");
        assertEquals(new BigDecimal("5250.00"), balance("1002003001"));
        AccountTransaction original = transactionDao.findById(t.getId()).get();
        assertNotNull(original.getReversedById());
        AccountTransaction rev = transactionDao.findById(original.getReversedById()).get();
        assertEquals(TransactionType.REVERSAL_DEBIT, rev.getTxnType());
        assertEquals(original.getValueDate(), rev.getValueDate());
    }

    @Test
    public void transferReversalReversesBothLegs() {
        TransferRequest tr = new TransferRequest("1002003007", "1002003003", new BigDecimal("700.00"));
        String ref = transferService.transfer(tr);
        ApprovalRequest req = request(ref, "Customer sent to wrong account");
        loginAs("admin");
        approvalService.approve(req.getId(), null);
        assertEquals(new BigDecimal("42000.00"), balance("1002003007"));
        assertEquals(new BigDecimal("18340.75"), balance("1002003003"));
        List<AccountTransaction> legs = transactionDao.findByReferenceOrderByIdAsc(ref);
        assertNotNull(legs.get(0).getReversedById());
        assertNotNull(legs.get(1).getReversedById());
    }

    @Test(expected = BankingException.class)
    public void cannotReverseTwice() {
        AccountTransaction t = transactionService.deposit(new TransactionRequest("1002003001", 50.0, null));
        reversalService.reverse(t.getReference(), "duplicate", "admin");
        reversalService.prepare(t.getReference(), "again");
    }

    @Test(expected = BankingException.class)
    public void cannotReverseAReversal() {
        AccountTransaction t = transactionService.deposit(new TransactionRequest("1002003001", 50.0, null));
        AccountTransaction rev = reversalService.reverse(t.getReference(), "duplicate", "admin").get(0);
        reversalService.prepare(rev.getReference(), "undo");
    }

    @Test(expected = BankingException.class)
    public void reasonRequired() {
        AccountTransaction t = transactionService.deposit(new TransactionRequest("1002003001", 50.0, null));
        reversalService.prepare(t.getReference(), "");
    }

    @Test(expected = BankingException.class)
    public void oldEntriesNeedACr() {
        reversalService.prepare("TXNSEED000000001", "late correction");
    }
}

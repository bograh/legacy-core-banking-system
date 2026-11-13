package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.BulkPaymentBatch;
import com.hpb.cbs.entity.BulkPaymentLine;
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

import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "atlasops", roles = "CUSTOMER")
public class BulkPaymentServiceTest {

    private static final String PAYROLL = "routing,account,name,amount,reference\n"
            + "021000021,44100012,Jane Porter,1250.00,Salary Nov\n"
            + "026009593,90031177,Luis Ortega,1310.55,Salary Nov\n"
            + "011000015,1002003002,John Doe,980.00,Salary Nov\n";

    @Autowired
    private BulkPaymentService bulkPaymentService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountDao accountDao;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private ApprovalRequest requestFor(BulkPaymentBatch b) {
        for (ApprovalRequest r : approvalService.pending()) {
            if (r.getPayload().contains(b.getBatchRef())) {
                return r;
            }
        }
        return null;
    }

    @Test
    public void uploadedFileWaitsForApproval() {
        BulkPaymentBatch b = bulkPaymentService.upload("1002003005", "payroll-nov.csv", PAYROLL);
        assertEquals(3, b.getLineCount());
        assertEquals(new BigDecimal("3540.55"), b.getTotalAmount());
        assertEquals(BulkPaymentBatch.PENDING_APPROVAL, b.getStatus());
        assertEquals(new BigDecimal("3540.55"), requestFor(b).getAmount());
    }

    @Test
    public void approvedFileIsPaid() {
        BulkPaymentBatch b = bulkPaymentService.upload("1002003005", "payroll-nov.csv", PAYROLL);
        loginAs("teller2");
        approvalService.approve(requestFor(b).getId(), "Payroll as expected");
        assertEquals(1, bulkPaymentService.processApproved());
        assertEquals(BulkPaymentBatch.COMPLETED, bulkPaymentService.find(b.getBatchRef()).getStatus());
        assertEquals(new BigDecimal("246458.45"), accountDao.findByAccountNumber("1002003005").getBalance());
        assertEquals(new BigDecimal("2180.50"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test
    public void batchStopsAtFirstLineThatCannotBePaid() {
        BulkPaymentBatch b = bulkPaymentService.upload("1002003004", "suppliers.csv",
                "021000021,44100012,Fresh Farms,100.00,INV 1\n021000021,44100099,Big Ovens,5000.00,INV 2\n");
        loginAs("teller2");
        approvalService.approve(requestFor(b).getId(), "ok");
        bulkPaymentService.processApproved();
        assertEquals(BulkPaymentBatch.FAILED, bulkPaymentService.find(b.getBatchRef()).getStatus());
        List<BulkPaymentLine> lines = bulkPaymentService.lines(b);
        assertEquals(BulkPaymentLine.PAID, lines.get(0).getStatus());
        assertEquals(BulkPaymentLine.FAILED, lines.get(1).getStatus());
    }

    @Test(expected = BankingException.class)
    public void fileWithInvalidLinesIsRejected() {
        bulkPaymentService.upload("1002003005", "bad.csv", "021000021,44100012,Jane Porter,abc,Salary\n");
    }

    @Test
    public void rejectedFileIsNotPaid() {
        BulkPaymentBatch b = bulkPaymentService.upload("1002003005", "payroll-nov.csv", PAYROLL);
        loginAs("teller2");
        approvalService.reject(requestFor(b).getId(), "Customer did not confirm");
        assertEquals(0, bulkPaymentService.processApproved());
        assertEquals(BulkPaymentBatch.REJECTED, bulkPaymentService.find(b.getBatchRef()).getStatus());
    }
}

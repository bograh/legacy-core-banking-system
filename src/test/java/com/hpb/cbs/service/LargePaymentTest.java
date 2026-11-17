package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.repository.BeneficiaryRepository;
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
import static org.junit.Assert.assertNotNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "jdoe", roles = "CUSTOMER")
public class LargePaymentTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private BeneficiaryRepository beneficiaryRepository;

    @Autowired
    private AccountDao accountDao;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private ExternalPaymentRequest payLandlord(String amount) {
        ExternalPaymentRequest r = new ExternalPaymentRequest();
        r.setRequestId("lp-" + amount);
        r.setFromAccount("1002003001");
        for (Beneficiary b : beneficiaryRepository.findAll()) {
            if ("55501234".equals(b.getAccountNumber())) {
                r.setBeneficiaryId(b.getId());
            }
        }
        r.setAmount(new BigDecimal(amount));
        r.setReference("Annual rent");
        return r;
    }

    private ApprovalRequest requestFor(ExternalPayment p) {
        for (ApprovalRequest r : approvalService.pending()) {
            if (r.getPayload().contains(p.getPaymentRef())) {
                return r;
            }
        }
        return null;
    }

    @Test
    public void largePaymentIsHeldWithoutDebit() {
        ExternalPayment p = paymentService.sendExternal(payLandlord("5000.00"), "jdoe");
        assertEquals(ExternalPayment.HELD, p.getStatus());
        assertNotNull(requestFor(p));
        assertEquals(new BigDecimal("5250.00"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test
    public void approvalReleasesPaymentToClearing() {
        ExternalPayment p = paymentService.sendExternal(payLandlord("5000.00"), "jdoe");
        ApprovalRequest req = requestFor(p);
        loginAs("teller2");
        approvalService.approve(req.getId(), "Called customer back");
        assertEquals(ExternalPayment.PENDING, paymentService.findPayment(p.getPaymentRef()).getStatus());
        assertNotNull(paymentService.findPayment(p.getPaymentRef()).getValueDate());
        assertEquals(new BigDecimal("248.50"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test
    public void rejectedPaymentIsNeverDebited() {
        ExternalPayment p = paymentService.sendExternal(payLandlord("5000.00"), "jdoe");
        ApprovalRequest req = requestFor(p);
        loginAs("teller2");
        approvalService.reject(req.getId(), "Customer did not confirm");
        assertEquals(ExternalPayment.REJECTED, paymentService.findPayment(p.getPaymentRef()).getStatus());
        assertEquals(new BigDecimal("5250.00"), accountDao.findByAccountNumber("1002003001").getBalance());
    }

    @Test
    public void paymentBelowThresholdGoesStraightThrough() {
        ExternalPayment p = paymentService.sendExternal(payLandlord("4999.99"), "jdoe");
        assertEquals(ExternalPayment.PENDING, p.getStatus());
    }
}

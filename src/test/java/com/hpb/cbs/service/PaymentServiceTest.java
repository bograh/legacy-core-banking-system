package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.BeneficiaryRepository;
import com.hpb.cbs.repository.ExternalPaymentRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class PaymentServiceTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private BeneficiaryRepository beneficiaryRepository;

    @Autowired
    private ExternalPaymentRepository paymentRepository;

    @Autowired
    private AccountDao accountDao;

    private Long beneficiary(String accountNumber) {
        for (Beneficiary b : beneficiaryRepository.findAll()) {
            if (b.getAccountNumber().equals(accountNumber)) {
                return b.getId();
            }
        }
        throw new IllegalStateException(accountNumber);
    }

    private ExternalPaymentRequest request(String requestId, String beneficiaryAccount, String amount) {
        ExternalPaymentRequest r = new ExternalPaymentRequest();
        r.setRequestId(requestId);
        r.setFromAccount("1002003002");
        r.setBeneficiaryId(beneficiary(beneficiaryAccount));
        r.setAmount(new BigDecimal(amount));
        r.setReference("Invoice 2231");
        return r;
    }

    @Test
    public void routingNumberChecksum() {
        assertTrue(PaymentService.isValidRoutingNumber("123456780"));
        assertFalse(PaymentService.isValidRoutingNumber("123456789"));
        assertFalse(PaymentService.isValidRoutingNumber("12345"));
    }

    @Test
    public void paymentDebitsAmountAndFee() {
        ExternalPayment p = paymentService.sendExternal(request("r-1", "55501234", "100.00"), "jdoe");
        assertEquals(ExternalPayment.PENDING, p.getStatus());
        assertEquals(new BigDecimal("1099.00"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test
    public void completedRequestIsNotPaidAgain() {
        ExternalPayment first = paymentService.sendExternal(request("r-2", "55501234", "100.00"), "jdoe");
        first.setStatus(ExternalPayment.SETTLED);
        paymentRepository.save(first);

        ExternalPayment again = paymentService.sendExternal(request("r-2", "55501234", "100.00"), "jdoe");
        assertEquals(first.getPaymentRef(), again.getPaymentRef());
        assertEquals(new BigDecimal("1099.00"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test(expected = BankingException.class)
    public void cannotUseAnotherCustomersBeneficiary() {
        paymentService.sendExternal(request("r-3", "30044551", "10.00"), "jdoe");
    }

    @Test
    public void clearingSettlesOrReturns() {
        ExternalPayment ok = paymentService.sendExternal(request("r-4", "55501234", "50.00"), "jdoe");
        ExternalPayment bad = paymentService.sendExternal(request("r-5", "88776000", "40.00"), "jdoe");

        // clearing only sends on or after the value date
        Date now = Date.from(ok.getValueDate().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant());
        paymentService.processClearing(now);
        assertEquals(ExternalPayment.SENT, ok.getStatus());

        paymentService.processClearing(new Date(now.getTime() + 5 * 60 * 1000));
        assertEquals(ExternalPayment.SETTLED, ok.getStatus());
        assertEquals(ExternalPayment.RETURNED, bad.getStatus());
        // 1200.50 - 51.50 - 41.50 + 40.00 (returned, fee kept)
        assertEquals(new BigDecimal("1147.50"), accountDao.findByAccountNumber("1002003002").getBalance());
    }
}

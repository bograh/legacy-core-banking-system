package com.hpb.cbs.service;

import com.hpb.cbs.dto.BeneficiaryRequest;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.dto.StandingOrderRequest;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.entity.StandingOrder;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.BeneficiaryRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "jdoe", roles = "CUSTOMER")
public class PayeeAndStandingOrderTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private StandingOrderService standingOrderService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private BeneficiaryRepository beneficiaryRepository;

    private Beneficiary addPayee() {
        BeneficiaryRequest req = new BeneficiaryRequest();
        req.setAccountName("Coastal Plumbing LLC");
        req.setNickname("Plumber");
        req.setBankCode("021000021");
        req.setAccountNumber("77100442");
        return paymentService.addBeneficiary(accountService.findCustomerByUsername("jdoe"), req);
    }

    private ExternalPaymentRequest pay(Beneficiary b, String amount) {
        ExternalPaymentRequest r = new ExternalPaymentRequest();
        r.setRequestId("po-" + amount);
        r.setFromAccount("1002003001");
        r.setBeneficiaryId(b.getId());
        r.setAmount(new BigDecimal(amount));
        return r;
    }

    @Test
    public void newPayeeCanReceiveSmallPayments() {
        Beneficiary b = addPayee();
        assertTrue(b.isCoolingOff());
        ExternalPayment p = paymentService.sendExternal(pay(b, "500.00"), "jdoe");
        assertEquals(ExternalPayment.PENDING, p.getStatus());
    }

    @Test(expected = BankingException.class)
    public void newPayeeLimitedForTheFirstDay() {
        paymentService.sendExternal(pay(addPayee(), "750.00"), "jdoe");
    }

    @Test
    public void existingPayeesAreNotLimited() {
        for (Beneficiary b : beneficiaryRepository.findByCustomerUsername("jdoe")) {
            assertFalse(b.isCoolingOff());
        }
    }

    @Test
    public void renamingAPayeeKeepsTheAccount() {
        Beneficiary b = addPayee();
        BeneficiaryRequest change = new BeneficiaryRequest();
        change.setNickname("Plumber (Coastal)");
        Beneficiary after = paymentService.updateBeneficiary(b, change);
        assertEquals("Plumber (Coastal)", after.getNickname());
        assertEquals("77100442", after.getAccountNumber());
        assertEquals("021000021", after.getBankCode());
    }

    @Test
    public void pausedStandingOrderIsNotDue() {
        StandingOrderRequest req = new StandingOrderRequest();
        req.setFromAccount("1002003001");
        req.setToAccount("1002003002");
        req.setAmount(new BigDecimal("25.00"));
        req.setDayOfMonth(LocalDate.now().getDayOfMonth());
        StandingOrder so = standingOrderService.create(req);
        assertTrue(standingOrderService.due(LocalDate.now()).contains(so));

        standingOrderService.pause(so);
        assertFalse(standingOrderService.due(LocalDate.now()).contains(so));

        StandingOrder resumed = standingOrderService.resume(so);
        assertEquals(StandingOrder.ACTIVE, resumed.getStatus());
        assertFalse(resumed.getNextRunDate().isBefore(LocalDate.now()));
    }

    @Test
    public void amendChangesAmountAndDay() {
        StandingOrderRequest req = new StandingOrderRequest();
        req.setFromAccount("1002003001");
        req.setToAccount("1002003002");
        req.setAmount(new BigDecimal("25.00"));
        req.setDayOfMonth(3);
        StandingOrder so = standingOrderService.amend(standingOrderService.create(req), new BigDecimal("40"), 20, null);
        assertEquals(new BigDecimal("40.00"), so.getAmount());
        assertEquals(20, so.getDayOfMonth());
        assertEquals(20, so.getNextRunDate().getDayOfMonth());
    }
}

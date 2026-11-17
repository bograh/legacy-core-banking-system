package com.hpb.cbs.service;

import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.AmlAlert;
import com.hpb.cbs.entity.AmlCase;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Notification;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.AmlAlertRepository;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
public class AmlCaseAndAlertTest {

    @Autowired
    private AmlCaseService caseService;

    @Autowired
    private AmlAlertRepository alertRepository;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private CustomerAlertService alertService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountService accountService;

    private void loginAs(String user, String... roles) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList(roles)));
    }

    private AmlAlert alert(String account, String amount) {
        AmlAlert a = new AmlAlert();
        a.setAccountNumber(account);
        a.setRule(AmlAlert.RULE_STRUCTURING);
        a.setAmount(new BigDecimal(amount));
        a.setDetails("3 cash deposits");
        a.setCreatedAt(LocalDateTime.now());
        return alertRepository.save(a);
    }

    @Test
    public void alertsOnTheSameAccountShareACase() {
        AmlCase first = caseService.escalate(alert("1002003004", "9800.00").getId());
        AmlCase second = caseService.escalate(alert("1002003004", "9900.00").getId());
        assertEquals(first.getId(), second.getId());
        assertEquals(2, caseService.alerts(first).size());
    }

    @Test(expected = BankingException.class)
    public void sarNeedsTheMlro() {
        AmlCase c = caseService.escalate(alert("1002003004", "9800.00").getId());
        ApprovalRequest r = caseService.requestSar(c.getId(), "Repeated deposits just under the threshold");
        loginAs("teller2", "ROLE_TELLER");
        approvalService.approve(r.getId(), "ok");
    }

    @Test
    public void approvedSarIsFiled() {
        AmlCase c = caseService.escalate(alert("1002003004", "9800.00").getId());
        ApprovalRequest r = caseService.requestSar(c.getId(), "Repeated deposits just under the threshold");
        assertEquals(AmlCase.SAR_PENDING, caseService.find(c.getId()).getStatus());
        loginAs("mlro1", "ROLE_ADMIN", "ROLE_TELLER");
        approvalService.approve(r.getId(), "File it");
        AmlCase after = caseService.find(c.getId());
        assertEquals(AmlCase.SAR_FILED, after.getStatus());
        assertNotNull(after.getSarReference());
    }

    @Test
    public void largeDebitRaisesAnAlert() {
        alertService.scan();
        transferService.transfer(new TransferRequest("1002003001", "1002003002", new BigDecimal("1500.00")));
        assertTrue(alertService.scan() >= 1);
        List<Notification> inbox = alertService.inbox(accountService.findCustomerByUsername("jdoe").getId());
        assertEquals(Notification.LARGE_DEBIT, inbox.get(0).getEvent());
    }
}

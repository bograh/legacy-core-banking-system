package com.hpb.cbs.service;

import com.hpb.cbs.dao.CustomerDao;
import com.hpb.cbs.dto.CustomerDto;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Customer;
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "teller1", roles = "TELLER")
public class KycServiceTest {

    @Autowired
    private KycService kycService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private CustomerDao customerDao;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    private Customer newCustomer() {
        CustomerDto dto = new CustomerDto();
        dto.setFirstName("Efua");
        dto.setLastName("Mensah");
        dto.setKycStatus(KycService.PENDING);
        return accountService.createCustomer(dto);
    }

    @Test
    public void approvalVerifiesCustomerAndOpensRequestedAccount() {
        Customer c = newCustomer();
        ApprovalRequest req = kycService.submitForVerification(c.getId(), "SAVINGS", new BigDecimal("250.00"));
        assertEquals(KycService.PENDING, customerDao.findById(c.getId()).get().getKycStatus());

        loginAs("teller2");
        approvalService.approve(req.getId(), "Passport and utility bill seen");
        Customer after = customerDao.findById(c.getId()).get();
        assertEquals(KycService.VERIFIED, after.getKycStatus());
        assertEquals(1, accountService.getAllAccounts().stream()
                .filter(a -> c.getCustomerNumber().equals(a.getCustomerNumber())).count());
        assertNull(kycService.pendingRequest(c.getId()));
    }

    @Test
    public void rejectionMarksCustomerRejected() {
        Customer c = newCustomer();
        ApprovalRequest req = kycService.submitForVerification(c.getId(), null, null);
        loginAs("teller2");
        approvalService.reject(req.getId(), "Address proof older than 3 months");
        assertEquals(KycService.REJECTED, customerDao.findById(c.getId()).get().getKycStatus());
    }

    @Test(expected = BankingException.class)
    public void onlyOneVerificationRequestAtATime() {
        Customer c = newCustomer();
        kycService.submitForVerification(c.getId(), null, null);
        kycService.submitForVerification(c.getId(), null, null);
    }

    @Test(expected = BankingException.class)
    public void savingsMinimumCheckedWhenSubmitted() {
        Customer c = newCustomer();
        kycService.submitForVerification(c.getId(), "SAVINGS", new BigDecimal("10.00"));
    }

    @Test(expected = BankingException.class)
    public void verifiedCustomerCannotBeResubmitted() {
        Customer jdoe = accountService.findCustomerByUsername("jdoe");
        kycService.submitForVerification(jdoe.getId(), null, null);
    }
}

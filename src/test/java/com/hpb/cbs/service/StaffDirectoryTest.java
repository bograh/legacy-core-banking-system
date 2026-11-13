package com.hpb.cbs.service;

import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.StaffUser;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.StaffUserRepository;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "admin", roles = {"ADMIN", "TELLER"})
public class StaffDirectoryTest {

    @Autowired
    private StaffDirectory staffDirectory;

    @Autowired
    private StaffUserRepository staffUserRepository;

    @Autowired
    private ApprovalService approvalService;

    private void loginAs(String user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
    }

    @Test
    public void newUserHasTemporaryPassword() {
        String temporary = staffDirectory.create("kmorgan", "Kofi Morgan", StaffUser.ROLE_TELLER, null);
        StaffUser u = staffUserRepository.findByUsername("kmorgan");
        assertTrue(u.isMustChangePassword());
        assertTrue(staffDirectory.passwordEncoder().matches(temporary, u.getPasswordHash()));
        UserDetails d = staffDirectory.loadUserByUsername("kmorgan");
        assertEquals(1, d.getAuthorities().size());
    }

    @Test(expected = BankingException.class)
    public void configuredUsernamesCannotBeReused() {
        staffDirectory.create("teller1", "Someone", StaffUser.ROLE_TELLER, null);
    }

    @Test
    public void limitsComeFromRoleOrUser() {
        assertEquals(new BigDecimal("100000.00"), staffDirectory.approvalLimit("sowusu"));
        assertEquals(new BigDecimal("25000.00"), staffDirectory.approvalLimit("lbaptiste"));
        assertEquals(new BigDecimal("10000.00"), staffDirectory.approvalLimit("teller2"));
        assertNull(staffDirectory.approvalLimit("admin"));
    }

    @Test(expected = BankingException.class)
    public void tellerCannotApproveAboveTheirLimit() {
        loginAs("teller1");
        TransactionRequest tr = new TransactionRequest("1002003007", 12000.0, "Deposit for house");
        ApprovalRequest req = approvalService.submit(ApprovalRequest.TYPE_LARGE_WITHDRAWAL, "1002003007",
                new BigDecimal("12000.00"), tr, "Withdrawal 12000");
        loginAs("teller2");
        approvalService.approve(req.getId(), "ok");
    }

    @Test
    public void accountLocksAfterFiveWrongPasswords() {
        for (int i = 0; i < StaffDirectory.MAX_FAILED_LOGINS; i++) {
            staffDirectory.onBadPassword(new AuthenticationFailureBadCredentialsEvent(
                    new UsernamePasswordAuthenticationToken("nadjei", "wrong"), new BadCredentialsException("bad")));
        }
        assertEquals(StaffUser.LOCKED, staffUserRepository.findByUsername("nadjei").getStatus());
        assertFalse(staffDirectory.loadUserByUsername("nadjei").isAccountNonLocked());
    }

    @Test
    public void passwordChangeClearsTheTemporaryFlag() {
        String temporary = staffDirectory.create("kmorgan", "Kofi Morgan", StaffUser.ROLE_TELLER, null);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("kmorgan", "n/a",
                AuthorityUtils.createAuthorityList("ROLE_TELLER")));
        staffDirectory.changeOwnPassword(temporary, "RiverStone42x");
        assertFalse(staffDirectory.mustChangePassword("kmorgan"));
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.entity.StaffUser;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.StaffUserRepository;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.RandomStringUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Staff users and approval limits (CBS-2519, IA-2026-04).
 *
 * Approval limits: what a member of staff may approve in the approval queue, by the amount of the
 * request. Defaults by role, overridable per user. The users configured in SecurityConfig get the
 * default for their role.
 *
 * @author jokafor
 * @since 4.10
 */
@Service
public class StaffDirectory implements UserDetailsService {

    public static final int MAX_FAILED_LOGINS = 5;

    /** null = no limit */
    public static final Map<String, BigDecimal> ROLE_LIMITS;

    /** in-memory users from SecurityConfig, until LDAP (CBS-1150) */
    private static final Map<String, String> CONFIG_USERS;

    static {
        Map<String, BigDecimal> limits = new HashMap<String, BigDecimal>();
        limits.put(StaffUser.ROLE_TELLER, new BigDecimal("10000.00"));
        limits.put(StaffUser.ROLE_SUPERVISOR, new BigDecimal("100000.00"));
        limits.put(StaffUser.ROLE_ADMIN, null);
        ROLE_LIMITS = Collections.unmodifiableMap(limits);
        Map<String, String> users = new HashMap<String, String>();
        users.put("admin", StaffUser.ROLE_ADMIN);
        users.put("teller1", StaffUser.ROLE_TELLER);
        users.put("teller2", StaffUser.ROLE_TELLER);
        CONFIG_USERS = Collections.unmodifiableMap(users);
    }

    private static final List<String> RESERVED = Arrays.asList("admin", "teller1", "teller2", "jdoe", "asmith",
            "kmensah", "mgarcia", "atlasops", "cardnet", "system", "batch", "standing-order");

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Autowired
    private StaffUserRepository staffUserRepository;

    @Autowired
    private AuditService auditService;

    // --------------------------------------------------------------- login

    @Override
    public UserDetails loadUserByUsername(String username) {
        StaffUser u = staffUserRepository.findByUsername(username);
        if (u == null) {
            throw new UsernameNotFoundException(username);
        }
        return User.withUsername(u.getUsername())
                .password(u.getPasswordHash())
                .authorities(authorities(u.getRole()))
                .accountLocked(StaffUser.LOCKED.equals(u.getStatus()))
                .disabled(StaffUser.DISABLED.equals(u.getStatus()))
                .build();
    }

    static List<GrantedAuthority> authorities(String role) {
        if (StaffUser.ROLE_ADMIN.equals(role)) {
            return AuthorityUtils.createAuthorityList("ROLE_ADMIN", "ROLE_TELLER");
        }
        if (StaffUser.ROLE_SUPERVISOR.equals(role)) {
            return AuthorityUtils.createAuthorityList("ROLE_TELLER", "ROLE_SUPERVISOR");
        }
        return AuthorityUtils.createAuthorityList("ROLE_TELLER");
    }

    public PasswordEncoder passwordEncoder() {
        return passwordEncoder;
    }

    @EventListener
    @Transactional
    public void onBadPassword(AuthenticationFailureBadCredentialsEvent event) {
        StaffUser u = staffUserRepository.findByUsername(String.valueOf(event.getAuthentication().getPrincipal()));
        if (u == null || !StaffUser.ACTIVE.equals(u.getStatus())) {
            return;
        }
        u.setFailedLogins(u.getFailedLogins() + 1);
        if (u.getFailedLogins() >= MAX_FAILED_LOGINS) {
            u.setStatus(StaffUser.LOCKED);
            auditService.log("STAFF_LOCKED", "STAFF_USER", u.getId(), u.getUsername() + " after "
                    + u.getFailedLogins() + " failed logins");
        }
        staffUserRepository.save(u);
    }

    @EventListener
    @Transactional
    public void onLogin(AuthenticationSuccessEvent event) {
        StaffUser u = staffUserRepository.findByUsername(event.getAuthentication().getName());
        if (u != null) {
            u.setFailedLogins(0);
            u.setLastLoginAt(LocalDateTime.now());
            staffUserRepository.save(u);
        }
    }

    // ------------------------------------------------------------- limits

    /**
     * @return the most the user may approve, or null for no limit
     */
    public BigDecimal approvalLimit(String username) {
        StaffUser u = staffUserRepository.findByUsername(username);
        if (u != null) {
            return u.getApprovalLimit() != null ? u.getApprovalLimit() : ROLE_LIMITS.get(u.getRole());
        }
        String role = CONFIG_USERS.get(username);
        return role == null ? null : ROLE_LIMITS.get(role);
    }

    // -------------------------------------------------------------- admin

    /** @return the temporary password, shown once to the administrator */
    @Transactional
    public String create(String username, String fullName, String role, BigDecimal limit) {
        username = StringUtils.trimToEmpty(username).toLowerCase();
        if (!username.matches("[a-z][a-z0-9._-]{2,49}")) {
            throw new BankingException("Usernames are 3-50 lower-case letters, digits, dot, dash or underscore");
        }
        if (RESERVED.contains(username) || staffUserRepository.findByUsername(username) != null) {
            throw new BankingException("Username " + username + " is taken");
        }
        checkRole(role);
        StaffUser u = new StaffUser();
        u.setUsername(username);
        u.setFullName(StringUtils.abbreviate(StringUtils.trimToNull(fullName), 100));
        u.setRole(role);
        u.setApprovalLimit(limit);
        String temporary = temporaryPassword();
        u.setPasswordHash(passwordEncoder.encode(temporary));
        u.setMustChangePassword(true);
        u.setCreatedBy(SecurityUtils.currentUsername());
        u.setCreatedAt(LocalDateTime.now());
        u = staffUserRepository.save(u);
        auditService.log("STAFF_CREATED", "STAFF_USER", u.getId(), username + " " + role
                + (limit == null ? "" : " limit " + limit));
        return temporary;
    }

    @Transactional
    public StaffUser update(Long id, String fullName, String role, BigDecimal limit) {
        StaffUser u = find(id);
        checkRole(role);
        String before = u.getRole() + "/" + u.getApprovalLimit();
        u.setFullName(StringUtils.abbreviate(StringUtils.trimToNull(fullName), 100));
        u.setRole(role);
        u.setApprovalLimit(limit);
        auditService.log("STAFF_UPDATED", "STAFF_USER", u.getId(), u.getUsername() + " " + before + " -> "
                + role + "/" + limit);
        return staffUserRepository.save(u);
    }

    @Transactional
    public StaffUser setStatus(Long id, String status) {
        StaffUser u = find(id);
        if (!Arrays.asList(StaffUser.ACTIVE, StaffUser.LOCKED, StaffUser.DISABLED).contains(status)) {
            throw new BankingException("Unknown status " + status);
        }
        if (u.getUsername().equals(SecurityUtils.currentUsername())) {
            throw new BankingException("You cannot change your own status");
        }
        u.setStatus(status);
        if (StaffUser.ACTIVE.equals(status)) {
            u.setFailedLogins(0);
        }
        auditService.log("STAFF_" + status, "STAFF_USER", u.getId(), u.getUsername());
        return staffUserRepository.save(u);
    }

    /** @return the temporary password */
    @Transactional
    public String resetPassword(Long id) {
        StaffUser u = find(id);
        String temporary = temporaryPassword();
        u.setPasswordHash(passwordEncoder.encode(temporary));
        u.setMustChangePassword(true);
        u.setFailedLogins(0);
        if (StaffUser.LOCKED.equals(u.getStatus())) {
            u.setStatus(StaffUser.ACTIVE);
        }
        staffUserRepository.save(u);
        auditService.log("STAFF_PASSWORD_RESET", "STAFF_USER", u.getId(), u.getUsername());
        return temporary;
    }

    @Transactional
    public void changeOwnPassword(String current, String replacement) {
        StaffUser u = staffUserRepository.findByUsername(SecurityUtils.currentUsername());
        if (u == null) {
            throw new BankingException("Your password is managed in the server configuration");
        }
        if (!passwordEncoder.matches(StringUtils.defaultString(current), u.getPasswordHash())) {
            throw new BankingException("Current password is wrong");
        }
        if (replacement == null || replacement.length() < 10 || !replacement.matches(".*\\d.*")
                || !replacement.matches(".*[A-Za-z].*")) {
            throw new BankingException("Use at least 10 characters with letters and digits");
        }
        if (passwordEncoder.matches(replacement, u.getPasswordHash())) {
            throw new BankingException("Choose a different password");
        }
        u.setPasswordHash(passwordEncoder.encode(replacement));
        u.setMustChangePassword(false);
        u.setPasswordChangedAt(LocalDateTime.now());
        staffUserRepository.save(u);
        auditService.log("STAFF_PASSWORD_CHANGED", "STAFF_USER", u.getId(), u.getUsername());
    }

    public boolean mustChangePassword(String username) {
        StaffUser u = staffUserRepository.findByUsername(username);
        return u != null && u.isMustChangePassword();
    }

    private static void checkRole(String role) {
        if (!ROLE_LIMITS.containsKey(role)) {
            throw new BankingException("Unknown role " + role);
        }
    }

    private static String temporaryPassword() {
        return RandomStringUtils.randomAlphabetic(6) + RandomStringUtils.randomNumeric(4);
    }

    public StaffUser find(Long id) {
        return staffUserRepository.findById(id).orElseThrow(() -> new BankingException("Staff user not found: " + id));
    }

    public List<StaffUser> all() {
        return staffUserRepository.findAllByOrderByUsernameAsc();
    }
}

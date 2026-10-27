package com.hpb.cbs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hpb.cbs.dao.CustomerDao;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.Constants;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * KYC verification by a second officer (CBS-2468). The officer who onboards a customer can no longer
 * mark them VERIFIED; the customer stays PENDING until another member of staff approves the
 * KYC_VERIFICATION request. An account requested at onboarding is opened on approval.
 *
 * @author salvarez
 * @since 4.9
 */
@Service
public class KycService {

    private static final Logger log = LoggerFactory.getLogger(KycService.class);

    public static final String PENDING = "PENDING";
    public static final String VERIFIED = "VERIFIED";
    public static final String REJECTED = "REJECTED";

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * @param accountType optional SAVINGS / CURRENT account to open once verified
     */
    public ApprovalRequest submitForVerification(Long customerId, String accountType, BigDecimal initialDeposit) {
        Customer c = accountService.getCustomer(customerId);
        if (VERIFIED.equals(c.getKycStatus())) {
            throw new BankingException("Customer " + c.getCustomerNumber() + " is already verified");
        }
        if (pendingRequest(customerId) != null) {
            throw new BankingException("KYC verification for " + c.getCustomerNumber() + " is already awaiting approval");
        }
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("customerId", customerId);
        payload.put("customerNumber", c.getCustomerNumber());
        String summary = "KYC " + c.getCustomerNumber() + " " + c.getFullName();
        if (StringUtils.isNotBlank(accountType)) {
            AccountType type;
            try {
                type = AccountType.valueOf(accountType.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new BankingException("Unknown account type: " + accountType);
            }
            BigDecimal initial = initialDeposit == null ? BigDecimal.ZERO : initialDeposit;
            if (type == AccountType.SAVINGS && initial.compareTo(Constants.MIN_OPENING_BALANCE_SAVINGS) < 0) {
                throw new BankingException("Savings accounts require a minimum opening deposit of "
                        + Constants.MIN_OPENING_BALANCE_SAVINGS);
            }
            payload.put("accountType", type.name());
            payload.put("initialDeposit", initial.toPlainString());
            summary += ", then open " + type.name() + " with " + initial.toPlainString();
        }
        return approvalService.submit(ApprovalRequest.TYPE_KYC_VERIFICATION, null, null, payload, summary);
    }

    /**
     * Called by ApprovalService once a second officer has approved.
     */
    @Transactional
    public void verified(Map<String, Object> payload) {
        Long customerId = Long.valueOf(payload.get("customerId").toString());
        Customer c = accountService.getCustomer(customerId);
        c.setKycStatus(VERIFIED);
        customerDao.save(c);
        auditService.log("KYC_VERIFIED", "CUSTOMER", c.getId(), c.getCustomerNumber());
        if (payload.get("accountType") != null) {
            OpenAccountRequest req = new OpenAccountRequest();
            req.setCustomerId(customerId);
            req.setAccountType(payload.get("accountType").toString());
            req.setInitialDeposit(new BigDecimal(payload.get("initialDeposit").toString()));
            Account a = accountService.openAccount(req);
            log.info("KYC approved for {}, opened {}", c.getCustomerNumber(), a.getAccountNumber());
        }
    }

    @Transactional
    public void rejected(Map<String, Object> payload, String comment) {
        Customer c = accountService.getCustomer(Long.valueOf(payload.get("customerId").toString()));
        c.setKycStatus(REJECTED);
        customerDao.save(c);
        auditService.log("KYC_REJECTED", "CUSTOMER", c.getId(), c.getCustomerNumber() + ": " + comment);
    }

    public ApprovalRequest pendingRequest(Long customerId) {
        for (ApprovalRequest r : approvalService.pending()) {
            if (ApprovalRequest.TYPE_KYC_VERIFICATION.equals(r.getRequestType())
                    && customerId.toString().equals(String.valueOf(readMap(r).get("customerId")))) {
                return r;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(ApprovalRequest r) {
        try {
            return objectMapper.readValue(r.getPayload(), Map.class);
        } catch (Exception e) {
            throw new BankingException("Corrupt approval payload " + r.getId(), e);
        }
    }
}

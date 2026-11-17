package com.hpb.cbs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.ApprovalRequestRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Maker-checker. Operations above the threshold are stored as a request and only executed once a
 * second member of staff approves them.
 *
 * @author jokafor
 * @since 4.4.2 (IA-2021-07)
 */
@Service
public class ApprovalService {

    private static final Logger log = LoggerFactory.getLogger(ApprovalService.class);

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private LoanService loanService;

    @Autowired
    private ReversalService reversalService;

    @Autowired
    private AccountServicingService accountServicingService;

    @Autowired
    private KycService kycService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private DormancyService dormancyService;

    @Autowired
    private BulkPaymentService bulkPaymentService;

    @Autowired
    private AmlCaseService amlCaseService;

    @Autowired
    private StaffDirectory staffDirectory;

    @Autowired
    private AuditService auditService;

    @Autowired
    private ObjectMapper objectMapper;

    public boolean requiresApproval(BigDecimal amount) {
        return amount != null && amount.compareTo(Constants.APPROVAL_THRESHOLD) >= 0;
    }

    @Transactional
    public ApprovalRequest submit(String type, String accountNumber, BigDecimal amount, Object payload, String summary) {
        ApprovalRequest req = new ApprovalRequest();
        req.setRequestType(type);
        req.setAccountNumber(accountNumber);
        req.setAmount(amount);
        try {
            req.setPayload(objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            throw new BankingException("Could not store approval payload", e);
        }
        req.setSummary(summary);
        req.setMakerUsername(SecurityUtils.currentUsername());
        req.setCreatedAt(new Date());
        req = approvalRequestRepository.save(req);
        auditService.log("APPROVAL_SUBMITTED", "APPROVAL", req.getId(), type + " " + summary);
        return req;
    }

    @Transactional
    public ApprovalRequest approve(Long id, String comment) {
        ApprovalRequest req = find(id);
        if (!ApprovalRequest.PENDING.equals(req.getStatus())) {
            throw new BankingException("Request " + id + " is already " + req.getStatus());
        }
        String checker = SecurityUtils.currentUsername();
        if (req.getMakerUsername() == checker) {
            throw new BankingException("Maker cannot approve their own request");
        }
        BigDecimal limit = staffDirectory.approvalLimit(req.getMakerUsername());
        if (limit != null && req.getAmount() != null && req.getAmount().compareTo(limit) > 0) {
            throw new BankingException("Request " + id + " is for " + req.getAmount() + ", above your approval limit of "
                    + limit);
        }
        execute(req, checker);
        req.setStatus(ApprovalRequest.APPROVED);
        req.setCheckerUsername(checker);
        req.setDecisionComment(comment);
        req.setDecidedAt(new Date());
        auditService.log("APPROVAL_APPROVED", "APPROVAL", req.getId(), req.getRequestType() + " by " + checker);
        log.info("Approval {} ({}) approved by {}", id, req.getRequestType(), checker);
        return approvalRequestRepository.save(req);
    }

    @Transactional
    public ApprovalRequest reject(Long id, String comment) {
        ApprovalRequest req = find(id);
        if (!ApprovalRequest.PENDING.equals(req.getStatus())) {
            throw new BankingException("Request " + id + " is already " + req.getStatus());
        }
        req.setStatus(ApprovalRequest.REJECTED);
        req.setCheckerUsername(SecurityUtils.currentUsername());
        req.setDecisionComment(comment);
        req.setDecidedAt(new Date());
        if (ApprovalRequest.TYPE_LOAN.equals(req.getRequestType())) {
            loanService.reject(readMap(req).get("loanNumber").toString(), comment);
        } else if (ApprovalRequest.TYPE_KYC_VERIFICATION.equals(req.getRequestType())) {
            kycService.rejected(readMap(req), comment);
        } else if (ApprovalRequest.TYPE_LARGE_PAYMENT.equals(req.getRequestType())) {
            paymentService.rejectHeld((String) readMap(req).get("paymentRef"), comment);
        } else if (ApprovalRequest.TYPE_BULK_PAYMENT.equals(req.getRequestType())) {
            bulkPaymentService.rejected((String) readMap(req).get("batchRef"), comment);
        } else if (ApprovalRequest.TYPE_SAR_FILING.equals(req.getRequestType())) {
            amlCaseService.sarRejected((String) readMap(req).get("caseRef"), comment);
        }
        auditService.log("APPROVAL_REJECTED", "APPROVAL", req.getId(), req.getRequestType() + ": " + comment);
        return approvalRequestRepository.save(req);
    }

    private void execute(ApprovalRequest req, String checker) {
        try {
            if (ApprovalRequest.TYPE_LARGE_WITHDRAWAL.equals(req.getRequestType())) {
                TransactionRequest tr = objectMapper.readValue(req.getPayload(), TransactionRequest.class);
                transactionService.withdraw(tr);
            } else if (ApprovalRequest.TYPE_OVERDRAFT_CHANGE.equals(req.getRequestType())) {
                Map<String, Object> m = readMap(req);
                accountService.changeOverdraftLimit((String) m.get("accountNumber"),
                        new BigDecimal(m.get("limit").toString()));
            } else if (ApprovalRequest.TYPE_LOAN.equals(req.getRequestType())) {
                loanService.approveAndDisburse(readMap(req).get("loanNumber").toString(), checker);
            } else if (ApprovalRequest.TYPE_REVERSAL.equals(req.getRequestType())) {
                Map<String, Object> m = readMap(req);
                reversalService.reverse((String) m.get("reference"), (String) m.get("reason"), checker);
            } else if (ApprovalRequest.TYPE_ACCOUNT_UNFREEZE.equals(req.getRequestType())
                    || ApprovalRequest.TYPE_ACCOUNT_CLOSURE.equals(req.getRequestType())
                    || ApprovalRequest.TYPE_HOLD_RELEASE.equals(req.getRequestType())
                    || ApprovalRequest.TYPE_CARD_LIMIT.equals(req.getRequestType())) {
                accountServicingService.execute(req.getRequestType(), readMap(req));
            } else if (ApprovalRequest.TYPE_KYC_VERIFICATION.equals(req.getRequestType())) {
                kycService.verified(readMap(req));
            } else if (ApprovalRequest.TYPE_LARGE_PAYMENT.equals(req.getRequestType())) {
                paymentService.releaseHeld((String) readMap(req).get("paymentRef"));
            } else if (ApprovalRequest.TYPE_TD_BREAK.equals(req.getRequestType())) {
                termDepositService.breakEarly((String) readMap(req).get("depositNumber"));
            } else if (ApprovalRequest.TYPE_REACTIVATION.equals(req.getRequestType())) {
                dormancyService.reactivate(readMap(req));
            } else if (ApprovalRequest.TYPE_BULK_PAYMENT.equals(req.getRequestType())) {
                bulkPaymentService.approved((String) readMap(req).get("batchRef"));
            } else if (ApprovalRequest.TYPE_SAR_FILING.equals(req.getRequestType())) {
                amlCaseService.sarApproved((String) readMap(req).get("caseRef"));
            } else {
                throw new BankingException("Unknown request type " + req.getRequestType());
            }
        } catch (BankingException e) {
            throw e;
        } catch (Exception e) {
            throw new BankingException("Could not execute approved request " + req.getId(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(ApprovalRequest req) {
        try {
            return objectMapper.readValue(req.getPayload(), Map.class);
        } catch (Exception e) {
            throw new BankingException("Corrupt approval payload " + req.getId(), e);
        }
    }

    public ApprovalRequest find(Long id) {
        return approvalRequestRepository.findById(id)
                .orElseThrow(() -> new BankingException("Approval request not found: " + id));
    }

    public List<ApprovalRequest> pending() {
        return approvalRequestRepository.findByStatusOrderByCreatedAtAsc(ApprovalRequest.PENDING);
    }

    public List<ApprovalRequest> recent() {
        return approvalRequestRepository.findTop50ByOrderByCreatedAtDesc();
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AmlAlert;
import com.hpb.cbs.entity.AmlCase;
import com.hpb.cbs.entity.AmlCaseNote;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.AmlAlertRepository;
import com.hpb.cbs.repository.AmlCaseNoteRepository;
import com.hpb.cbs.repository.AmlCaseRepository;
import com.hpb.cbs.util.LedgerUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * AML case management (CBS-2515, CMP-2026-14). Alerts are escalated into a case per account; the
 * investigator records notes and either closes the case or asks for a SAR, which the MLRO (an
 * ADMIN other than the investigator) approves in the approval queue.
 *
 * @author dlee
 * @since 4.10
 */
@Service
public class AmlCaseService {

    private static final List<String> OPEN_STATES = Arrays.asList(AmlCase.OPEN, AmlCase.INVESTIGATING, AmlCase.SAR_PENDING);

    @Autowired
    private AmlCaseRepository caseRepository;

    @Autowired
    private AmlCaseNoteRepository noteRepository;

    @Autowired
    private AmlAlertRepository alertRepository;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AuditService auditService;

    /** escalates the alert into the account's open case, or a new one */
    @Transactional
    public AmlCase escalate(Long alertId) {
        AmlAlert alert = alertRepository.findById(alertId).orElseThrow(() -> new BankingException("Alert not found: " + alertId));
        if (alert.getCaseId() != null) {
            throw new BankingException("Alert " + alertId + " is already on a case");
        }
        List<AmlCase> open = caseRepository.findByAccountNumberAndStatusIn(alert.getAccountNumber(), OPEN_STATES);
        AmlCase c;
        if (open.isEmpty()) {
            c = new AmlCase();
            c.setCaseRef("AMC" + LedgerUtil.randomDigits(8));
            c.setAccountNumber(alert.getAccountNumber());
            Account account = accountDao.findByAccountNumber(alert.getAccountNumber());
            if (account != null && account.getCustomer() != null) {
                c.setCustomerName(StringUtils.abbreviate(account.getCustomer().getFullName(), 100));
            }
            c.setOpenedBy(SecurityUtils.currentUsername());
            c.setOpenedAt(LocalDateTime.now());
            c = caseRepository.save(c);
            auditService.log("AML_CASE_OPENED", "AML_CASE", c.getId(), c.getCaseRef() + " " + c.getAccountNumber());
        } else {
            c = open.get(0);
        }
        alert.setStatus("ESCALATED");
        alert.setReviewedBy(SecurityUtils.currentUsername());
        alert.setReviewedAt(LocalDateTime.now());
        alert.setCaseId(c.getId());
        alertRepository.save(alert);
        note(c, "Alert " + alert.getId() + " (" + alert.getRule() + " " + alert.getAmount() + ") added to the case");
        return c;
    }

    @Transactional
    public AmlCase assign(Long caseId, String investigator) {
        AmlCase c = openCase(caseId);
        if (StringUtils.isBlank(investigator)) {
            throw new BankingException("Choose an investigator");
        }
        c.setAssignedTo(investigator.trim());
        if (AmlCase.OPEN.equals(c.getStatus())) {
            c.setStatus(AmlCase.INVESTIGATING);
        }
        note(c, "Assigned to " + c.getAssignedTo());
        return caseRepository.save(c);
    }

    @Transactional
    public AmlCaseNote addNote(Long caseId, String text) {
        if (StringUtils.isBlank(text)) {
            throw new BankingException("The note is empty");
        }
        return note(find(caseId), text);
    }

    @Transactional
    public AmlCase close(Long caseId, String outcome) {
        AmlCase c = openCase(caseId);
        if (AmlCase.SAR_PENDING.equals(c.getStatus())) {
            throw new BankingException("A SAR is awaiting approval for " + c.getCaseRef());
        }
        if (StringUtils.isBlank(outcome)) {
            throw new BankingException("Record why the case is closed");
        }
        c.setStatus(AmlCase.CLOSED);
        c.setOutcome(StringUtils.abbreviate(outcome, 200));
        c.setClosedAt(LocalDateTime.now());
        note(c, "Closed, no further action: " + outcome);
        auditService.log("AML_CASE_CLOSED", "AML_CASE", c.getId(), c.getCaseRef() + " " + outcome);
        return caseRepository.save(c);
    }

    @Transactional
    public ApprovalRequest requestSar(Long caseId, String grounds) {
        AmlCase c = openCase(caseId);
        if (AmlCase.SAR_PENDING.equals(c.getStatus())) {
            throw new BankingException("A SAR is already awaiting approval for " + c.getCaseRef());
        }
        if (StringUtils.isBlank(grounds)) {
            throw new BankingException("State the grounds for suspicion");
        }
        BigDecimal total = BigDecimal.ZERO;
        for (AmlAlert a : alerts(c)) {
            total = total.add(a.getAmount() == null ? BigDecimal.ZERO : a.getAmount());
        }
        c.setStatus(AmlCase.SAR_PENDING);
        caseRepository.save(c);
        note(c, "SAR requested: " + grounds);
        return approvalService.submit(ApprovalRequest.TYPE_SAR_FILING, c.getAccountNumber(), total,
                Collections.singletonMap("caseRef", c.getCaseRef()),
                "File SAR for " + c.getCaseRef() + " (" + c.getAccountNumber() + "): " + StringUtils.abbreviate(grounds, 120));
    }

    /** approval executed: only the MLRO function (ADMIN) may file */
    @Transactional
    public void sarApproved(String caseRef) {
        if (!SecurityUtils.hasRole("ADMIN")) {
            throw new BankingException("Only the MLRO can approve a SAR");
        }
        AmlCase c = byRef(caseRef);
        c.setStatus(AmlCase.SAR_FILED);
        c.setSarReference("SAR-" + LocalDate.now().getYear() + "-" + LedgerUtil.randomDigits(6));
        c.setOutcome("SAR filed " + c.getSarReference());
        c.setClosedAt(LocalDateTime.now());
        caseRepository.save(c);
        note(c, "SAR filed as " + c.getSarReference() + " by " + SecurityUtils.currentUsername());
        auditService.log("AML_SAR_FILED", "AML_CASE", c.getId(), c.getCaseRef() + " " + c.getSarReference());
    }

    @Transactional
    public void sarRejected(String caseRef, String comment) {
        AmlCase c = byRef(caseRef);
        c.setStatus(AmlCase.INVESTIGATING);
        caseRepository.save(c);
        note(c, "SAR not approved: " + StringUtils.defaultString(comment));
    }

    private AmlCaseNote note(AmlCase c, String text) {
        AmlCaseNote n = new AmlCaseNote();
        n.setCaseId(c.getId());
        n.setAuthor(SecurityUtils.currentUsername());
        n.setNote(StringUtils.abbreviate(text, 1000));
        n.setCreatedAt(LocalDateTime.now());
        return noteRepository.save(n);
    }

    private AmlCase openCase(Long caseId) {
        AmlCase c = find(caseId);
        if (!c.isOpen()) {
            throw new BankingException("Case " + c.getCaseRef() + " is " + c.getStatus());
        }
        return c;
    }

    public AmlCase find(Long id) {
        return caseRepository.findById(id).orElseThrow(() -> new BankingException("Case not found: " + id));
    }

    public AmlCase byRef(String caseRef) {
        AmlCase c = caseRepository.findByCaseRef(caseRef);
        if (c == null) {
            throw new BankingException("Case not found: " + caseRef);
        }
        return c;
    }

    public List<AmlCase> recent() {
        return caseRepository.findTop200ByOrderByOpenedAtDesc();
    }

    public List<AmlAlert> alerts(AmlCase c) {
        return alertRepository.findByCaseIdOrderByCreatedAtAsc(c.getId());
    }

    public List<AmlCaseNote> notes(AmlCase c) {
        return noteRepository.findByCaseIdOrderByCreatedAtAsc(c.getId());
    }
}

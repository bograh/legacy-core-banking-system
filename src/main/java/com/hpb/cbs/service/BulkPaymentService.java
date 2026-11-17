package com.hpb.cbs.service;

import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.BulkPaymentBatch;
import com.hpb.cbs.entity.BulkPaymentLine;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.BulkPaymentBatchRepository;
import com.hpb.cbs.repository.BulkPaymentLineRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/**
 * Bulk and payroll payments (CBS-2511). A business customer uploads a CSV of payments from one
 * account; the file is checked line by line, approved as a whole by a member of staff, and then paid
 * by BulkPaymentJob. Lines to HPB accounts (routing 011000015) are internal transfers.
 *
 * File format, one payment per line, optional header:
 * <pre>routing number, account number, name, amount, reference</pre>
 *
 * @author salvarez
 * @since 4.10
 */
@Service
public class BulkPaymentService {

    private static final Logger log = LoggerFactory.getLogger(BulkPaymentService.class);

    @Autowired
    private BulkPaymentBatchRepository batchRepository;

    @Autowired
    private BulkPaymentLineRepository lineRepository;

    @Autowired
    private AccountService accountService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AuditService auditService;

    @Transactional
    public BulkPaymentBatch upload(String fromAccount, String fileName, String content) {
        Account from = accountService.getActiveAccount(fromAccount);
        List<BulkPaymentLine> lines = parse(content);
        BigDecimal total = BigDecimal.ZERO;
        for (BulkPaymentLine l : lines) {
            total = total.add(l.getAmount());
        }
        BulkPaymentBatch batch = new BulkPaymentBatch();
        batch.setBatchRef("BLK" + LedgerUtil.randomDigits(10));
        batch.setAccount(from);
        batch.setFileName(fileName == null ? null : StringUtils.abbreviate(fileName, 100));
        batch.setLineCount(lines.size());
        batch.setTotalAmount(total);
        batch.setCreatedBy(SecurityUtils.currentUsername());
        batch.setCreatedAt(new Date());
        batch = batchRepository.save(batch);
        for (BulkPaymentLine l : lines) {
            l.setBatch(batch);
            lineRepository.save(l);
        }
        approvalService.submit(ApprovalRequest.TYPE_BULK_PAYMENT, from.getAccountNumber(), total,
                Collections.singletonMap("batchRef", batch.getBatchRef()),
                "Bulk " + batch.getBatchRef() + ": " + lines.size() + " payments, total " + total + " from "
                        + from.getAccountNumber());
        auditService.log("BULK_UPLOADED", "ACCOUNT", from.getId(), batch.getBatchRef() + " " + lines.size()
                + " lines " + total);
        return batch;
    }

    List<BulkPaymentLine> parse(String content) {
        if (StringUtils.isBlank(content)) {
            throw new BankingException("The file is empty");
        }
        List<BulkPaymentLine> lines = new ArrayList<BulkPaymentLine>();
        List<String> errors = new ArrayList<String>();
        String[] rows = content.replace("\r", "").split("\n");
        int no = 0;
        for (int i = 0; i < rows.length; i++) {
            String row = rows[i].trim();
            if (row.isEmpty()) {
                continue;
            }
            String[] f = row.split(",", -1);
            if (i == 0 && f.length > 0 && !f[0].trim().matches("\\d+")) {
                continue;
            }
            no++;
            if (f.length < 4) {
                errors.add("Line " + (i + 1) + ": expected routing, account, name, amount[, reference]");
                continue;
            }
            BulkPaymentLine l = new BulkPaymentLine();
            l.setLineNo(no);
            l.setBankCode(f[0].trim());
            l.setAccountNumber(f[1].trim());
            l.setAccountName(StringUtils.abbreviate(f[2].trim(), 100));
            l.setReference(f.length > 4 ? StringUtils.abbreviate(f[4].trim(), 140) : null);
            try {
                l.setAmount(new BigDecimal(f[3].trim()).setScale(2, RoundingMode.HALF_UP));
            } catch (NumberFormatException e) {
                errors.add("Line " + (i + 1) + ": amount '" + f[3].trim() + "' is not a number");
                continue;
            }
            if (l.getAmount().signum() <= 0) {
                errors.add("Line " + (i + 1) + ": amount must be positive");
            } else if (!PaymentService.isValidRoutingNumber(l.getBankCode())) {
                errors.add("Line " + (i + 1) + ": invalid routing number " + l.getBankCode());
            } else if (l.getAccountNumber().isEmpty() || l.getAccountNumber().length() > 34) {
                errors.add("Line " + (i + 1) + ": invalid account number");
            } else if (l.isInternal() && !exists(l.getAccountNumber())) {
                errors.add("Line " + (i + 1) + ": no HPB account " + l.getAccountNumber());
            } else {
                lines.add(l);
            }
        }
        if (!errors.isEmpty()) {
            throw new BankingException(errors.size() + " line(s) rejected. " + StringUtils.join(errors.subList(0,
                    Math.min(5, errors.size())), "; "));
        }
        if (lines.isEmpty()) {
            throw new BankingException("The file has no payments");
        }
        if (lines.size() > Constants.BULK_MAX_LINES) {
            throw new BankingException("A file can have up to " + Constants.BULK_MAX_LINES + " payments");
        }
        return lines;
    }

    private boolean exists(String accountNumber) {
        try {
            accountService.findAccount(accountNumber);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------ approval

    @Transactional
    public void approved(String batchRef) {
        BulkPaymentBatch b = find(batchRef);
        if (!BulkPaymentBatch.PENDING_APPROVAL.equals(b.getStatus())) {
            throw new BankingException("Batch " + batchRef + " is " + b.getStatus());
        }
        b.setStatus(BulkPaymentBatch.APPROVED);
        batchRepository.save(b);
    }

    @Transactional
    public void rejected(String batchRef, String comment) {
        BulkPaymentBatch b = find(batchRef);
        b.setStatus(BulkPaymentBatch.REJECTED);
        b.setError(StringUtils.abbreviate("Not approved: " + StringUtils.defaultString(comment), 200));
        batchRepository.save(b);
    }

    // ---------------------------------------------------------- processing

    /** called by BulkPaymentJob */
    public int processApproved() {
        int n = 0;
        for (BulkPaymentBatch b : batchRepository.findByStatusOrderByCreatedAtAsc(BulkPaymentBatch.APPROVED)) {
            process(b);
            n++;
        }
        return n;
    }

    /**
     * Pays the lines in order. Each line is its own transaction so that a line that fails (usually for
     * lack of funds) leaves the lines before it paid; the batch stops at the first failure and the
     * customer can retry once the account is funded.
     */
    public BulkPaymentBatch process(BulkPaymentBatch batch) {
        batch.setStatus(BulkPaymentBatch.PROCESSING);
        batch = batchRepository.save(batch);
        String from = batch.getAccount().getAccountNumber();
        for (BulkPaymentLine l : lineRepository.findByBatchIdOrderByLineNoAsc(batch.getId())) {
            if (BulkPaymentLine.PAID.equals(l.getStatus())) {
                continue;
            }
            try {
                if (l.isInternal()) {
                    TransferRequest tr = new TransferRequest(from, l.getAccountNumber(), l.getAmount());
                    tr.setRemarks(l.getReference() == null ? "Bulk " + batch.getBatchRef() : l.getReference());
                    l.setPaymentRef(transferService.transfer(tr));
                } else {
                    ExternalPayment p = paymentService.sendBulkLine(from, l.getBankCode(), l.getAccountNumber(),
                            l.getAccountName(), l.getAmount(), l.getReference(),
                            batch.getBatchRef() + "-" + l.getLineNo(), batch.getCreatedBy());
                    l.setPaymentRef(p.getPaymentRef());
                }
                l.setStatus(BulkPaymentLine.PAID);
                l.setError(null);
                lineRepository.save(l);
            } catch (RuntimeException e) {
                l.setStatus(BulkPaymentLine.FAILED);
                l.setError(StringUtils.abbreviate(e.getMessage(), 200));
                lineRepository.save(l);
                batch.setStatus(BulkPaymentBatch.FAILED);
                batch.setError(StringUtils.abbreviate("Stopped at line " + l.getLineNo() + ": " + e.getMessage(), 200));
                batch.setProcessedAt(new Date());
                log.warn("Bulk batch {} stopped at line {}: {}", batch.getBatchRef(), l.getLineNo(), e.getMessage());
                return batchRepository.save(batch);
            }
        }
        batch.setStatus(BulkPaymentBatch.COMPLETED);
        batch.setError(null);
        batch.setProcessedAt(new Date());
        auditService.log("BULK_COMPLETED", "ACCOUNT", batch.getAccount().getId(), batch.getBatchRef());
        return batchRepository.save(batch);
    }

    /** after a failure, once the problem (usually funds) is fixed: the job picks the batch up again */
    @Transactional
    public BulkPaymentBatch retry(String batchRef) {
        BulkPaymentBatch b = find(batchRef);
        if (!BulkPaymentBatch.FAILED.equals(b.getStatus())) {
            throw new BankingException("Only a failed batch can be retried");
        }
        for (BulkPaymentLine l : lineRepository.findByBatchIdOrderByLineNoAsc(b.getId())) {
            l.setStatus(BulkPaymentLine.PENDING);
            l.setError(null);
            lineRepository.save(l);
        }
        b.setStatus(BulkPaymentBatch.APPROVED);
        b.setError(null);
        auditService.log("BULK_RETRY", "ACCOUNT", b.getAccount().getId(), batchRef);
        return batchRepository.save(b);
    }

    public BulkPaymentBatch find(String batchRef) {
        BulkPaymentBatch b = batchRepository.findByBatchRef(batchRef);
        if (b == null) {
            throw new BankingException("Batch not found: " + batchRef);
        }
        return b;
    }

    public List<BulkPaymentLine> lines(BulkPaymentBatch b) {
        return lineRepository.findByBatchIdOrderByLineNoAsc(b.getId());
    }

    public List<BulkPaymentBatch> forUser(String username) {
        return batchRepository.findByAccountCustomerUsernameOrderByCreatedAtDesc(username);
    }

    public List<BulkPaymentBatch> recent() {
        return batchRepository.findTop100ByOrderByCreatedAtDesc();
    }
}

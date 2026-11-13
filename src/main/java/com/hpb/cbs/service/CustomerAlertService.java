package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.CardTransactionDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.AuditLog;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.Notification;
import com.hpb.cbs.entity.NotificationCursor;
import com.hpb.cbs.entity.NotificationPreference;
import com.hpb.cbs.repository.ApprovalRequestRepository;
import com.hpb.cbs.repository.AuditLogRepository;
import com.hpb.cbs.repository.NotificationCursorRepository;
import com.hpb.cbs.repository.NotificationPreferenceRepository;
import com.hpb.cbs.repository.NotificationRepository;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Customer alerts (CBS-2515): large debits, low balance, card declines and the outcome of requests
 * that went for approval. Like the notification microservice it replaces, it reads what has been
 * written since the last run (ledger, card authorisations, approval decisions in the audit log)
 * rather than being called from every service. A source is read from its latest row the first time,
 * so history is never alerted.
 *
 * Email and SMS go through the notification gateway, which is stubbed: the message is logged and
 * shown in the inbox.
 *
 * @author dlee
 * @since 4.10
 */
@Service
public class CustomerAlertService {

    private static final Logger log = LoggerFactory.getLogger(CustomerAlertService.class);

    static final String LEDGER = "ACCT_TXN";
    static final String CARDS = "CARD_TXN";
    static final String DECISIONS = "AUDIT_LOG";

    /** request types the customer asked for, so they hear back */
    private static final List<String> CUSTOMER_REQUESTS = Arrays.asList(ApprovalRequest.TYPE_LARGE_PAYMENT,
            ApprovalRequest.TYPE_LOAN, ApprovalRequest.TYPE_TD_BREAK, ApprovalRequest.TYPE_BULK_PAYMENT,
            ApprovalRequest.TYPE_OVERDRAFT_CHANGE, ApprovalRequest.TYPE_CARD_LIMIT, ApprovalRequest.TYPE_ACCOUNT_CLOSURE);

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationCursorRepository cursorRepository;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private CardTransactionDao cardTransactionDao;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    @Autowired
    private AccountDao accountDao;

    @Transactional
    public int scan() {
        return scanLedger() + scanCardDeclines() + scanDecisions();
    }

    int scanLedger() {
        NotificationCursor cursor = cursor(LEDGER);
        if (cursor == null) {
            AccountTransaction last = transactionDao.findTopByOrderByIdDesc();
            cursorRepository.save(new NotificationCursor(LEDGER, last == null ? 0 : last.getId()));
            return 0;
        }
        int sent = 0;
        for (AccountTransaction t : transactionDao.findTop1000ByIdGreaterThanOrderByIdAsc(cursor.getLastId())) {
            cursor.setLastId(t.getId());
            Customer c = t.getAccount().getCustomer();
            if (c == null || c.getUsername() == null || t.getTxnType().isCredit()) {
                continue;
            }
            NotificationPreference p = preferences(c.getId());
            if (t.getAmount().compareTo(p.getLargeDebitThreshold()) >= 0) {
                send(c, p, Notification.LARGE_DEBIT, "Payment of " + t.getAmount() + " from your account",
                        t.getAmount() + " left account " + mask(t.getAccount().getAccountNumber()) + ": "
                                + StringUtils.defaultString(t.getDescription()) + ". If you don't recognise it, call us.");
                sent++;
            }
            BigDecimal before = t.getBalanceAfter().add(t.getAmount());
            if (t.getBalanceAfter().compareTo(p.getLowBalanceThreshold()) < 0
                    && before.compareTo(p.getLowBalanceThreshold()) >= 0) {
                send(c, p, Notification.LOW_BALANCE, "Low balance on " + mask(t.getAccount().getAccountNumber()),
                        "Your balance is now " + t.getBalanceAfter() + ".");
                sent++;
            }
        }
        cursorRepository.save(cursor);
        return sent;
    }

    int scanCardDeclines() {
        NotificationCursor cursor = cursor(CARDS);
        if (cursor == null) {
            CardTransaction last = cardTransactionDao.findTopByOrderByIdDesc();
            cursorRepository.save(new NotificationCursor(CARDS, last == null ? 0 : last.getId()));
            return 0;
        }
        int sent = 0;
        for (CardTransaction ct : cardTransactionDao.findTop1000ByIdGreaterThanAndResultOrderByIdAsc(cursor.getLastId(), "DECLINED")) {
            cursor.setLastId(ct.getId());
            Customer c = ct.getCard().getAccount().getCustomer();
            if (c == null || c.getUsername() == null) {
                continue;
            }
            NotificationPreference p = preferences(c.getId());
            if (p.isCardDeclines()) {
                send(c, p, Notification.CARD_DECLINED, "Card " + ct.getCard().getMaskedNumber() + " declined",
                        ct.getAmount() + " at " + StringUtils.defaultString(ct.getMerchant()) + " was declined: "
                                + ct.getDeclineReason() + ".");
                sent++;
            }
        }
        cursorRepository.save(cursor);
        return sent;
    }

    int scanDecisions() {
        NotificationCursor cursor = cursor(DECISIONS);
        if (cursor == null) {
            AuditLog last = auditLogRepository.findTopByOrderByIdDesc();
            cursorRepository.save(new NotificationCursor(DECISIONS, last == null ? 0 : last.getId()));
            return 0;
        }
        int sent = 0;
        for (AuditLog a : auditLogRepository.findTop1000ByIdGreaterThanAndActionInOrderByIdAsc(cursor.getLastId(),
                Arrays.asList("APPROVAL_APPROVED", "APPROVAL_REJECTED"))) {
            cursor.setLastId(a.getId());
            ApprovalRequest r = approvalRequestRepository.findById(a.getEntityId()).orElse(null);
            if (r == null || r.getAccountNumber() == null || !CUSTOMER_REQUESTS.contains(r.getRequestType())) {
                continue;
            }
            Account account = accountDao.findByAccountNumber(r.getAccountNumber());
            Customer c = account == null ? null : account.getCustomer();
            if (c == null || c.getUsername() == null) {
                continue;
            }
            NotificationPreference p = preferences(c.getId());
            if (p.isRequestOutcomes()) {
                boolean approved = "APPROVAL_APPROVED".equals(a.getAction());
                send(c, p, Notification.REQUEST_DECIDED, describe(r) + (approved ? " approved" : " not approved"),
                        describe(r) + " on account " + mask(r.getAccountNumber()) + (approved ? " has been approved."
                                : " was not approved" + (r.getDecisionComment() == null ? "." : ": " + r.getDecisionComment())));
                sent++;
            }
        }
        cursorRepository.save(cursor);
        return sent;
    }

    private static String describe(ApprovalRequest r) {
        switch (r.getRequestType()) {
            case ApprovalRequest.TYPE_LARGE_PAYMENT: return "Your payment of " + r.getAmount();
            case ApprovalRequest.TYPE_LOAN: return "Your loan application for " + r.getAmount();
            case ApprovalRequest.TYPE_TD_BREAK: return "Your request to break a term deposit";
            case ApprovalRequest.TYPE_BULK_PAYMENT: return "Your bulk payment file (" + r.getAmount() + ")";
            case ApprovalRequest.TYPE_OVERDRAFT_CHANGE: return "Your overdraft change";
            case ApprovalRequest.TYPE_CARD_LIMIT: return "Your card limit increase";
            default: return "Your account closure request";
        }
    }

    private void send(Customer c, NotificationPreference p, String event, String subject, String body) {
        Notification n = new Notification();
        n.setCustomerId(c.getId());
        n.setEvent(event);
        n.setChannels("INBOX" + (p.isEmailEnabled() && c.getEmail() != null ? "+EMAIL" : "")
                + (p.isSmsEnabled() && c.getPhone() != null ? "+SMS" : ""));
        n.setSubject(StringUtils.abbreviate(subject, 150));
        n.setBody(StringUtils.abbreviate(body, 1000));
        n.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(n);
        if (!"INBOX".equals(n.getChannels())) {
            log.info("Notification gateway (stub): {} to customer {} via {}", event, c.getCustomerNumber(), n.getChannels());
        }
    }

    private NotificationCursor cursor(String source) {
        return cursorRepository.findById(source).orElse(null);
    }

    public NotificationPreference preferences(Long customerId) {
        NotificationPreference p = preferenceRepository.findById(customerId).orElse(null);
        if (p == null) {
            p = new NotificationPreference();
            p.setCustomerId(customerId);
        }
        return p;
    }

    @Transactional
    public NotificationPreference savePreferences(NotificationPreference p) {
        if (p.getLargeDebitThreshold() == null || p.getLargeDebitThreshold().signum() <= 0) {
            p.setLargeDebitThreshold(NotificationPreference.DEFAULT_LARGE_DEBIT);
        }
        if (p.getLowBalanceThreshold() == null || p.getLowBalanceThreshold().signum() < 0) {
            p.setLowBalanceThreshold(NotificationPreference.DEFAULT_LOW_BALANCE);
        }
        return preferenceRepository.save(p);
    }

    @Transactional
    public List<Notification> inbox(Long customerId) {
        List<Notification> list = notificationRepository.findTop100ByCustomerIdOrderByCreatedAtDesc(customerId);
        LocalDateTime now = LocalDateTime.now();
        for (Notification n : list) {
            if (n.getReadAt() == null) {
                n.setReadAt(now);
                notificationRepository.save(n);
            }
        }
        return list;
    }

    private static String mask(String accountNumber) {
        return accountNumber == null || accountNumber.length() < 4 ? "" : "..." + accountNumber.substring(accountNumber.length() - 4);
    }
}

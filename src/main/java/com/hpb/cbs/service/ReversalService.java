package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.LedgerUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Error correction (CBS-2415). A ledger entry is never edited or deleted: a reversal posts a contra
 * entry for each leg of the original (both legs for a transfer), back-valued to the original's
 * value date. Requested by a teller, executed when a supervisor approves (maker-checker,
 * {@link ApprovalService}).
 *
 * Card transactions go through disputes and external payments through a recall, not here.
 * Entries older than {@link #MAX_AGE_DAYS} need a data-fix CR.
 *
 * @author jokafor
 * @since 4.8.0 (CBS-2415)
 */
@Service
public class ReversalService {

    private static final Logger log = LoggerFactory.getLogger(ReversalService.class);

    static final int MAX_AGE_DAYS = 30;

    private static final Set<TransactionType> REVERSIBLE = EnumSet.of(TransactionType.DEPOSIT,
            TransactionType.WITHDRAWAL, TransactionType.TRANSFER_IN, TransactionType.TRANSFER_OUT, TransactionType.FEE);

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AuditService auditService;

    /**
     * Validates a reversal request and builds the approval payload.
     *
     * @return accountNumber, amount, summary and payload for {@link ApprovalService#submit}
     */
    public Map<String, Object> prepare(String reference, String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new BankingException("A reason is required for a reversal");
        }
        List<AccountTransaction> legs = legs(reference);
        Date oldest = DateUtil.daysAgo(MAX_AGE_DAYS);
        for (AccountTransaction t : legs) {
            if (t.getReversalOfId() != null) {
                throw new BankingException(reference + " is itself a reversal");
            }
            if (t.getReversedById() != null) {
                throw new BankingException(reference + " has already been reversed");
            }
            if (!REVERSIBLE.contains(t.getTxnType())) {
                throw new BankingException(t.getTxnType() + " entries cannot be reversed here");
            }
            if (t.getCreatedAt().before(oldest)) {
                throw new BankingException(reference + " is older than " + MAX_AGE_DAYS + " days; raise a data-fix CR");
            }
        }
        AccountTransaction first = legs.get(0);
        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("reference", reference);
        payload.put("reason", reason.trim());

        Map<String, Object> prepared = new LinkedHashMap<String, Object>();
        prepared.put("accountNumber", first.getAccount().getAccountNumber());
        prepared.put("amount", first.getAmount());
        prepared.put("payload", payload);
        String summary = "Reverse " + first.getTxnType() + " " + first.getAmount() + " on "
                + first.getAccount().getAccountNumber() + " ref " + reference + ": " + reason.trim();
        prepared.put("summary", summary.length() > 200 ? summary.substring(0, 200) : summary);
        return prepared;
    }

    /**
     * Posts the contra entries. Called once the reversal has been approved.
     */
    @Transactional
    public List<AccountTransaction> reverse(String reference, String reason, String approvedBy) {
        List<AccountTransaction> legs = legs(reference);
        String reversalRef = "REV" + LedgerUtil.randomDigits(13);
        List<AccountTransaction> posted = new ArrayList<AccountTransaction>();
        for (AccountTransaction original : legs) {
            Account account = original.getAccount();
            BigDecimal amount = original.getAmount();
            boolean credit = original.getTxnType().isCredit();
            account.setBalance(credit ? account.getBalance().subtract(amount) : account.getBalance().add(amount));
            accountDao.save(account);

            AccountTransaction rev = LedgerUtil.newEntry(account,
                    credit ? TransactionType.REVERSAL_DEBIT : TransactionType.REVERSAL_CREDIT, amount,
                    "Reversal of " + original.getReference() + " - " + reason, Constants.CHANNEL_BRANCH);
            rev.setReference(reversalRef);
            rev.setReversalOfId(original.getId());
            rev.setCounterpartyAccountNumber(original.getCounterpartyAccountNumber());
            rev.setValueDate(original.getValueDate() != null ? original.getValueDate()
                    : DateUtil.toLocalDate(original.getCreatedAt()));
            rev = transactionDao.save(rev);

            original.setReversedById(rev.getId());
            transactionDao.save(original);
            posted.add(rev);

            auditService.log("REVERSAL", "ACCOUNT", account.getId(), original.getTxnType() + " " + amount + " ref "
                    + reference + " reversed by " + reversalRef + ", approved by " + approvedBy + ": " + reason);
        }
        log.info("Reversed {} ({} legs) as {}", reference, legs.size(), reversalRef);
        return posted;
    }

    private List<AccountTransaction> legs(String reference) {
        if (StringUtils.isBlank(reference)) {
            throw new BankingException("Reference is required");
        }
        List<AccountTransaction> legs = transactionDao.findByReferenceOrderByIdAsc(reference.trim());
        if (legs.isEmpty()) {
            throw new BankingException("No transaction with reference " + reference);
        }
        return legs;
    }
}

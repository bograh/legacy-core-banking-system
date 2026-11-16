package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dao.CardDao;
import com.hpb.cbs.dao.CardTransactionDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.CardSettlementRecord;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.LedgerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Card clearing (CBS-2421). The network sends settlement records for earlier authorisations,
 * usually the next day. Each one releases the authorisation hold and debits the account with the
 * settled amount. Records with no matching authorisation (offline or force-posted transactions)
 * are debited directly. Authorisations never settled expire after {@code cbs.cards.auth-hold-days}.
 *
 * @author dlee
 * @since 4.8.0 (CBS-2421)
 */
@Service
public class CardSettlementService {

    private static final Logger log = LoggerFactory.getLogger(CardSettlementService.class);

    @Autowired
    private CardTransactionDao cardTransactionDao;

    @Autowired
    private CardDao cardDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AuditService auditService;

    @Value("${cbs.cards.auth-hold-days:7}")
    private int authHoldDays;

    @Transactional
    public Map<String, Object> settle(List<CardSettlementRecord> records) {
        int matched = 0;
        int forced = 0;
        List<String> rejected = new ArrayList<String>();
        BigDecimal total = BigDecimal.ZERO;
        Date now = new Date();

        for (CardSettlementRecord rec : records) {
            if (rec.getAmount() == null || rec.getAmount().signum() <= 0) {
                rejected.add(rec.getAuthCode() + ": invalid amount");
                continue;
            }
            BigDecimal amount = rec.getAmount().setScale(2, RoundingMode.HALF_UP);
            CardTransaction auth = rec.getAuthCode() == null ? null
                    : cardTransactionDao.findFirstByAuthCodeAndStatusOrderByCreatedAtAsc(rec.getAuthCode(),
                    CardTransaction.AUTHORISED);
            if (auth != null) {
                settleAuthorisation(auth, amount, rec.getMerchant(), now);
                matched++;
            } else {
                Card card = rec.getCardNumber() == null ? null : cardDao.findByCardNumber(rec.getCardNumber());
                if (card == null) {
                    rejected.add(rec.getAuthCode() + ": unknown card");
                    continue;
                }
                forcePost(card, amount, rec.getAuthCode(), rec.getMerchant(), now);
                forced++;
            }
            total = total.add(amount);
        }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("records", records.size());
        result.put("matched", matched);
        result.put("forcePosted", forced);
        result.put("rejected", rejected);
        result.put("totalSettled", total);
        auditService.log("CARD_SETTLEMENT", "CARD", null, records.size() + " records, " + matched + " matched, "
                + forced + " force-posted, " + rejected.size() + " rejected, total " + total);
        log.info("Card settlement: {} records, {} matched, {} force-posted, {} rejected",
                records.size(), matched, forced, rejected.size());
        return result;
    }

    private void settleAuthorisation(CardTransaction auth, BigDecimal amount, String merchant, Date now) {
        Account account = auth.getCard().getAccount();
        releaseHold(auth.getHoldId(), now);
        AccountTransaction txn = debit(account, amount, merchant == null ? auth.getMerchant() : merchant);
        auth.setStatus(CardTransaction.SETTLED);
        auth.setSettledAmount(amount);
        auth.setSettledAt(now);
        auth.setLedgerReference(txn.getReference());
        cardTransactionDao.save(auth);
    }

    private void forcePost(Card card, BigDecimal amount, String authCode, String merchant, Date now) {
        AccountTransaction txn = debit(card.getAccount(), amount, merchant);
        CardTransaction ct = new CardTransaction();
        ct.setCard(card);
        ct.setAmount(amount);
        ct.setMerchant(merchant);
        ct.setChannel("POS");
        ct.setResult("APPROVED");
        ct.setAuthCode(authCode);
        ct.setStatus(CardTransaction.SETTLED);
        ct.setSettledAmount(amount);
        ct.setSettledAt(now);
        ct.setCreatedAt(now);
        ct.setLedgerReference(txn.getReference());
        cardTransactionDao.save(ct);
        log.info("Force-posted {} on {} (no authorisation {})", amount, card.getMaskedNumber(), authCode);
    }

    private AccountTransaction debit(Account account, BigDecimal amount, String merchant) {
        account.setBalance(account.getBalance().subtract(amount));
        accountDao.save(account);
        return transactionDao.save(LedgerUtil.newEntry(account, TransactionType.CARD, amount,
                "Card purchase - " + (merchant == null ? "" : merchant), Constants.CHANNEL_API));
    }

    private void releaseHold(Long holdId, Date now) {
        if (holdId == null) {
            return;
        }
        AccountHold hold = accountHoldDao.findById(holdId).orElse(null);
        if (hold != null && "ACTIVE".equals(hold.getStatus())) {
            hold.setStatus("RELEASED");
            hold.setReleasedBy("SETTLEMENT");
            hold.setReleasedAt(now);
            accountHoldDao.save(hold);
        }
    }

    /**
     * Authorisations the network never settled: release the hold and mark them EXPIRED.
     */
    @Transactional
    public int expireStaleAuthorisations(Date now) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_MONTH, -authHoldDays);
        int n = 0;
        for (CardTransaction ct : cardTransactionDao.findByStatusAndCreatedAtBefore(CardTransaction.AUTHORISED,
                cal.getTime())) {
            releaseHold(ct.getHoldId(), now);
            ct.setStatus(CardTransaction.EXPIRED);
            cardTransactionDao.save(ct);
            n++;
        }
        if (n > 0) {
            auditService.log("CARD_AUTH_EXPIRED", "CARD", null, n + " authorisations expired");
        }
        return n;
    }
}

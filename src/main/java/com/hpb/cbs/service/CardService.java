package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dao.CardDao;
import com.hpb.cbs.dao.CardTransactionDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.LedgerUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * Debit card lifecycle and authorisation. Settlement of POS authorisations is in
 * {@link CardSettlementService}.
 *
 * @author dlee
 * @since 4.3.2 (CBS-1820)
 */
@Service
public class CardService {

    private static final Logger log = LoggerFactory.getLogger(CardService.class);

    private static final String EXPIRY_FORMAT = "MM/yy";
    private static final BigDecimal DEFAULT_DAILY_LIMIT = new BigDecimal("1000.00");

    @Autowired
    private CardDao cardDao;

    @Autowired
    private CardTransactionDao cardTransactionDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Value("${cbs.cards.auth-hold-days:7}")
    private int authHoldDays;

    @Transactional
    public Card issue(String accountNumber) {
        Account account = accountService.getActiveAccount(accountNumber);
        Card card = new Card();
        card.setCardNumber("4" + LedgerUtil.randomDigits(15));
        card.setAccount(account);
        card.setCardholderName(account.getCustomer().getFullName().toUpperCase());
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.YEAR, 3);
        card.setExpiry(new SimpleDateFormat(EXPIRY_FORMAT).format(cal.getTime()));
        card.setDailyLimit(DEFAULT_DAILY_LIMIT);
        card.setStatus(Card.STATUS_INACTIVE);
        card.setIssuedDate(new Date());
        card = cardDao.save(card);
        auditService.log("CARD_ISSUED", "CARD", card.getId(), card.getMaskedNumber() + " on " + accountNumber);
        return card;
    }

    @Transactional
    public Card activate(String cardNumber) {
        Card card = find(cardNumber);
        if (!Card.STATUS_INACTIVE.equals(card.getStatus())) {
            throw new BankingException("Card cannot be activated from status " + card.getStatus());
        }
        card.setStatus(Card.STATUS_ACTIVE);
        auditService.log("CARD_ACTIVATED", "CARD", card.getId(), card.getMaskedNumber());
        return cardDao.save(card);
    }

    @Transactional
    public Card block(String cardNumber, String reason) {
        Card card = find(cardNumber);
        card.setStatus(Card.STATUS_BLOCKED);
        card.setBlockReason(reason == null ? "Blocked" : reason);
        auditService.log("CARD_BLOCKED", "CARD", card.getId(), card.getMaskedNumber() + " " + reason);
        return cardDao.save(card);
    }

    @Transactional
    public Card unblock(String cardNumber) {
        Card card = find(cardNumber);
        if (!Card.STATUS_BLOCKED.equals(card.getStatus())) {
            throw new BankingException("Card is not blocked");
        }
        card.setStatus(Card.STATUS_ACTIVE);
        card.setBlockReason(null);
        auditService.log("CARD_UNBLOCKED", "CARD", card.getId(), card.getMaskedNumber());
        return cardDao.save(card);
    }

    @Transactional
    public Card changeDailyLimit(String cardNumber, BigDecimal limit) {
        if (limit == null || limit.signum() <= 0 || limit.compareTo(new BigDecimal("5000")) > 0) {
            throw new BankingException("Daily limit must be between 0 and 5000");
        }
        Card card = find(cardNumber);
        card.setDailyLimit(limit.setScale(2, RoundingMode.HALF_UP));
        auditService.log("CARD_LIMIT", "CARD", card.getId(), card.getMaskedNumber() + " limit " + limit);
        return cardDao.save(card);
    }

    @Transactional
    public CardAuthResponse authorize(CardAuthRequest req) {
        Card card = req.getCardNumber() == null ? null : cardDao.findByCardNumber(req.getCardNumber());
        if (card == null) {
            return new CardAuthResponse(false, CardAuthResponse.INVALID_CARD, "Invalid card", null);
        }
        String code = null;
        String message = null;
        BigDecimal amount = req.getAmount() == null ? BigDecimal.ZERO : req.getAmount().setScale(2, RoundingMode.HALF_UP);
        Account account = card.getAccount();

        if (!Card.STATUS_ACTIVE.equals(card.getStatus())) {
            code = CardAuthResponse.RESTRICTED_CARD;
            message = "Card not active";
        } else if ("ECOM".equalsIgnoreCase(req.getChannel()) && !card.isOnlineEnabled()) {
            code = CardAuthResponse.RESTRICTED_CARD;
            message = "Online purchases switched off by cardholder";
        } else if (isExpired(card)) {
            code = CardAuthResponse.EXPIRED_CARD;
            message = "Expired card";
        } else if (amount.signum() <= 0) {
            code = CardAuthResponse.INVALID_AMOUNT;
            message = "Invalid amount";
        } else if (spentToday(card).add(amount).compareTo(card.getDailyLimit()) > 0) {
            code = CardAuthResponse.LIMIT_EXCEEDED;
            message = "Daily limit exceeded";
        } else if (!account.isActive()) {
            code = CardAuthResponse.RESTRICTED_CARD;
            message = "Account not active";
        } else if (accountService.getSpendingPower(account).compareTo(amount) < 0) {
            code = CardAuthResponse.INSUFFICIENT_FUNDS;
            message = "Insufficient funds";
        }

        CardTransaction ct = new CardTransaction();
        ct.setCard(card);
        ct.setAmount(amount);
        ct.setMerchant(req.getMerchant());
        ct.setChannel("ATM".equalsIgnoreCase(req.getChannel()) ? "ATM" : "POS");
        ct.setCreatedAt(new Date());

        if (code != null) {
            ct.setResult("DECLINED");
            ct.setDeclineReason(message);
            cardTransactionDao.save(ct);
            log.info("Card {} declined ({}): {}", card.getMaskedNumber(), code, message);
            return new CardAuthResponse(false, code, message, null);
        }

        String authCode = LedgerUtil.randomDigits(6);
        ct.setResult("APPROVED");
        ct.setAuthCode(authCode);
        if ("ATM".equals(ct.getChannel())) {
            // cash has left the machine: debit now
            account.setBalance(account.getBalance().subtract(amount));
            accountDao.save(account);
            AccountTransaction txn = transactionDao.save(LedgerUtil.newEntry(account, TransactionType.CARD, amount,
                    "ATM withdrawal - " + (req.getMerchant() == null ? "" : req.getMerchant()), Constants.CHANNEL_API));
            ct.setStatus(CardTransaction.SETTLED);
            ct.setSettledAmount(amount);
            ct.setSettledAt(ct.getCreatedAt());
            ct.setLedgerReference(txn.getReference());
        } else {
            AccountHold hold = new AccountHold();
            hold.setAccount(account);
            hold.setAmount(amount);
            hold.setHoldType(AccountHold.TYPE_CARD);
            hold.setReason("Card authorisation " + authCode + " " + (req.getMerchant() == null ? "" : req.getMerchant()));
            hold.setPlacedBy(SecurityUtils.currentUsername());
            hold.setPlacedAt(ct.getCreatedAt());
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_MONTH, authHoldDays);
            hold.setExpiryDate(DateUtil.startOfDay(cal.getTime()));
            hold = accountHoldDao.save(hold);
            ct.setStatus(CardTransaction.AUTHORISED);
            ct.setHoldId(hold.getId());
        }
        cardTransactionDao.save(ct);
        return new CardAuthResponse(true, CardAuthResponse.APPROVED, "Approved", authCode);
    }

    private BigDecimal spentToday(Card card) {
        BigDecimal spent = cardTransactionDao.sumApprovedSince(card.getId(), DateUtil.startOfDay(new Date()));
        return spent == null ? BigDecimal.ZERO : spent;
    }

    private boolean isExpired(Card card) {
        try {
            Date expiry = new SimpleDateFormat(EXPIRY_FORMAT).parse(card.getExpiry());
            return expiry.before(new Date());
        } catch (ParseException e) {
            log.warn("Unparseable expiry on card {}", card.getMaskedNumber());
            return true;
        }
    }

    public Card find(String cardNumber) {
        Card card = cardDao.findByCardNumber(cardNumber);
        if (card == null) {
            throw new BankingException("Card not found");
        }
        return card;
    }

    public List<Card> forUser(String username) {
        return cardDao.findByAccountCustomerUsername(username);
    }

    public List<Card> all() {
        return cardDao.findAll();
    }

    public List<Card> forAccount(Account account) {
        return cardDao.findByAccountId(account.getId());
    }

    public List<CardTransaction> recentTransactions(Card card) {
        return cardTransactionDao.findTop50ByCardIdOrderByCreatedAtDesc(card.getId());
    }

    // ------------------------------------------------- cardholder self-service (CBS-2494)

    /** temporary: the cardholder can unfreeze it again themselves */
    @Transactional
    public Card freezeByCardholder(String cardNumber) {
        Card card = find(cardNumber);
        if (!Card.STATUS_ACTIVE.equals(card.getStatus())) {
            throw new BankingException("Only an active card can be frozen");
        }
        return block(cardNumber, Card.FROZEN_BY_CARDHOLDER);
    }

    @Transactional
    public Card unfreezeByCardholder(String cardNumber) {
        Card card = find(cardNumber);
        if (!card.isFrozenByCardholder()) {
            throw new BankingException("This card was blocked by the bank. Please call us to unblock it.");
        }
        return unblock(cardNumber);
    }

    /**
     * Lost or stolen: the card is stopped for good and a replacement is issued on the same account
     * with the same daily limit. The replacement arrives inactive and is activated as usual.
     */
    @Transactional
    public Card reportLost(String cardNumber, String circumstances) {
        Card card = find(cardNumber);
        if (Card.STATUS_LOST.equals(card.getStatus())) {
            throw new BankingException("Card already reported lost; replacement " + maskOf(card.getReplacedBy()));
        }
        card.setStatus(Card.STATUS_LOST);
        card.setBlockReason(circumstances == null || circumstances.trim().isEmpty() ? "Reported lost"
                : circumstances.length() > 100 ? circumstances.substring(0, 100) : circumstances);
        Card replacement = issue(card.getAccount().getAccountNumber());
        replacement.setDailyLimit(card.getDailyLimit());
        replacement.setOnlineEnabled(card.getOnlineEnabled());
        cardDao.save(replacement);
        card.setReplacedBy(replacement.getCardNumber());
        cardDao.save(card);
        auditService.log("CARD_LOST", "CARD", card.getId(), card.getMaskedNumber() + " replaced by "
                + replacement.getMaskedNumber());
        return replacement;
    }

    @Transactional
    public Card setOnlinePurchases(String cardNumber, boolean enabled) {
        Card card = find(cardNumber);
        card.setOnlineEnabled(enabled);
        auditService.log("CARD_ONLINE", "CARD", card.getId(), card.getMaskedNumber() + (enabled ? " on" : " off"));
        return cardDao.save(card);
    }

    /** shared with the card fraud team's rules; not used to decline at the moment */
    @Transactional
    public Card setTravelNotice(String cardNumber, LocalDate from, LocalDate to, String note) {
        Card card = find(cardNumber);
        if (from == null && to == null) {
            card.setTravelFrom(null);
            card.setTravelTo(null);
            card.setTravelNote(null);
        } else {
            if (from == null || to == null || to.isBefore(from)) {
                throw new BankingException("Enter the dates you are away");
            }
            if (to.isAfter(from.plusDays(90))) {
                throw new BankingException("Travel notices can cover up to 90 days");
            }
            card.setTravelFrom(from);
            card.setTravelTo(to);
            card.setTravelNote(note == null ? null : note.length() > 100 ? note.substring(0, 100) : note);
        }
        auditService.log("CARD_TRAVEL", "CARD", card.getId(), card.getMaskedNumber() + " " + from + ".." + to);
        return cardDao.save(card);
    }

    private static String maskOf(String cardNumber) {
        return cardNumber == null || cardNumber.length() < 4 ? "" : "**** " + cardNumber.substring(cardNumber.length() - 4);
    }
}

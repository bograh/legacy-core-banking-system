package com.hpb.cbs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.ApprovalRequestRepository;
import com.hpb.cbs.util.MoneyUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Back-office account servicing (CBS-2463).
 *
 * Freezing an account and placing a hold are protective and take effect immediately. Undoing them
 * (unfreeze, releasing a legal hold) and closing an account need a second member of staff, as do
 * overdraft limit changes.
 *
 * @author rkumar
 * @since 4.9
 */
@Service
public class AccountServicingService {

    private static final Logger log = LoggerFactory.getLogger(AccountServicingService.class);

    @Autowired
    private AccountService accountService;

    @Autowired
    private HoldService holdService;

    @Autowired
    private CardService cardService;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    @Autowired
    private ObjectMapper objectMapper;

    // ------------------------------------------------------------- requests

    public ApprovalRequest requestUnfreeze(String accountNumber, String reason) {
        Account account = accountService.findAccount(accountNumber);
        requireReason(reason);
        if (!Account.STATUS_FROZEN.equals(account.getStatus())) {
            throw new BankingException("Account " + accountNumber + " is not frozen");
        }
        ensureNotPending(accountNumber, ApprovalRequest.TYPE_ACCOUNT_UNFREEZE, null);
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("accountNumber", accountNumber);
        payload.put("reason", reason);
        return approvalService.submit(ApprovalRequest.TYPE_ACCOUNT_UNFREEZE, accountNumber, null, payload,
                "Unfreeze " + accountNumber + ": " + reason);
    }

    public ApprovalRequest requestClosure(String accountNumber, String reason) {
        Account account = accountService.findAccount(accountNumber);
        requireReason(reason);
        if (Account.STATUS_CLOSED.equals(account.getStatus())) {
            throw new BankingException("Account " + accountNumber + " is already closed");
        }
        if (account.getBalance().signum() != 0) {
            throw new BankingException("Account balance must be zero before closing (balance is "
                    + MoneyUtil.format(account.getBalance()) + ")");
        }
        for (AccountHold h : activeHolds(account)) {
            if (AccountHold.TYPE_LEGAL.equals(h.getHoldType()) || AccountHold.TYPE_MANUAL.equals(h.getHoldType())) {
                throw new BankingException("Account has an active " + h.getHoldType().toLowerCase()
                        + " hold (#" + h.getId() + "). Release it before closing the account");
            }
        }
        ensureNotPending(accountNumber, ApprovalRequest.TYPE_ACCOUNT_CLOSURE, null);
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("accountNumber", accountNumber);
        payload.put("reason", reason);
        return approvalService.submit(ApprovalRequest.TYPE_ACCOUNT_CLOSURE, accountNumber, null, payload,
                "Close " + accountNumber + ": " + reason);
    }

    public ApprovalRequest requestOverdraftChange(String accountNumber, BigDecimal limit) {
        Account account = accountService.findAccount(accountNumber);
        if (limit == null || limit.signum() < 0) {
            throw new BankingException("Invalid overdraft limit");
        }
        ensureNotPending(accountNumber, ApprovalRequest.TYPE_OVERDRAFT_CHANGE, null);
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("accountNumber", accountNumber);
        payload.put("limit", limit.toPlainString());
        return approvalService.submit(ApprovalRequest.TYPE_OVERDRAFT_CHANGE, accountNumber, limit, payload,
                "Overdraft " + account.getOverdraftLimit() + " -> " + limit + " on " + accountNumber);
    }

    /**
     * Manual (branch) holds are released straight away by the member of staff. Legal holds need a
     * second approver; returns the approval request, or null when the hold was released directly.
     */
    public ApprovalRequest requestHoldRelease(Long holdId, String reason) {
        AccountHold hold = accountHoldDao.findById(holdId)
                .orElseThrow(() -> new BankingException("Hold not found: " + holdId));
        if (!"ACTIVE".equals(hold.getStatus())) {
            throw new BankingException("Hold is not active");
        }
        if (AccountHold.TYPE_CARD.equals(hold.getHoldType())) {
            throw new BankingException("Card authorisation holds are released by settlement or expiry");
        }
        if (AccountHold.TYPE_MANUAL.equals(hold.getHoldType())) {
            holdService.release(holdId);
            return null;
        }
        requireReason(reason);
        String accountNumber = hold.getAccount().getAccountNumber();
        ensureNotPending(accountNumber, ApprovalRequest.TYPE_HOLD_RELEASE, holdId);
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("holdId", holdId);
        payload.put("reason", reason);
        return approvalService.submit(ApprovalRequest.TYPE_HOLD_RELEASE, accountNumber, hold.getAmount(), payload,
                "Release legal hold #" + holdId + " (" + hold.getAmount() + ") on " + accountNumber + ": " + reason);
    }

    /**
     * Lowering a card's daily limit takes effect at once; raising it needs a second approver
     * (CBS-2474). Returns the approval request, or null when the change was applied directly.
     */
    public ApprovalRequest requestCardLimit(String cardNumber, BigDecimal limit) {
        Card card = cardService.find(cardNumber);
        if (limit == null || limit.signum() <= 0 || limit.compareTo(new BigDecimal("5000")) > 0) {
            throw new BankingException("Daily limit must be between 0 and 5000");
        }
        if (limit.compareTo(card.getDailyLimit()) <= 0) {
            cardService.changeDailyLimit(cardNumber, limit);
            return null;
        }
        String accountNumber = card.getAccount().getAccountNumber();
        for (ApprovalRequest r : pendingFor(accountNumber)) {
            if (ApprovalRequest.TYPE_CARD_LIMIT.equals(r.getRequestType())
                    && cardNumber.equals(readMap(r).get("cardNumber"))) {
                throw new BankingException("There is already a request awaiting approval (#" + r.getId() + ")");
            }
        }
        Map<String, Object> payload = new HashMap<String, Object>();
        payload.put("cardNumber", cardNumber);
        payload.put("dailyLimit", limit.toPlainString());
        return approvalService.submit(ApprovalRequest.TYPE_CARD_LIMIT, accountNumber, limit, payload,
                "Card " + card.getMaskedNumber() + " daily limit " + card.getDailyLimit() + " -> " + limit
                        + " on " + accountNumber);
    }

    // ------------------------------------------------------------ execution

    /**
     * Called by ApprovalService once a second member of staff has approved.
     */
    @Transactional
    public void execute(String requestType, Map<String, Object> payload) {
        if (ApprovalRequest.TYPE_ACCOUNT_UNFREEZE.equals(requestType)) {
            accountService.unfreezeAccount((String) payload.get("accountNumber"), (String) payload.get("reason"));
        } else if (ApprovalRequest.TYPE_ACCOUNT_CLOSURE.equals(requestType)) {
            String accountNumber = (String) payload.get("accountNumber");
            Account account = accountService.findAccount(accountNumber);
            accountService.closeAccount(accountNumber);
            for (Card c : cardService.forAccount(account)) {
                if (!Card.STATUS_BLOCKED.equals(c.getStatus())) {
                    cardService.block(c.getCardNumber(), "Account closed");
                }
            }
            log.info("Account {} closed", accountNumber);
        } else if (ApprovalRequest.TYPE_HOLD_RELEASE.equals(requestType)) {
            holdService.release(Long.valueOf(payload.get("holdId").toString()));
        } else if (ApprovalRequest.TYPE_CARD_LIMIT.equals(requestType)) {
            cardService.changeDailyLimit((String) payload.get("cardNumber"),
                    new BigDecimal(payload.get("dailyLimit").toString()));
        } else {
            throw new BankingException("Not a servicing request: " + requestType);
        }
    }

    // --------------------------------------------------------------- helpers

    public List<ApprovalRequest> pendingFor(String accountNumber) {
        return approvalRequestRepository.findByAccountNumberAndStatusOrderByCreatedAtAsc(accountNumber,
                ApprovalRequest.PENDING);
    }

    private List<AccountHold> activeHolds(Account account) {
        List<AccountHold> active = new java.util.ArrayList<AccountHold>();
        for (AccountHold h : accountHoldDao.findByAccountIdOrderByPlacedAtDesc(account.getId())) {
            if ("ACTIVE".equals(h.getStatus())) {
                active.add(h);
            }
        }
        return active;
    }

    private void ensureNotPending(String accountNumber, String type, Long holdId) {
        for (ApprovalRequest r : pendingFor(accountNumber)) {
            if (!type.equals(r.getRequestType())) {
                continue;
            }
            if (holdId != null && !holdId.toString().equals(String.valueOf(readMap(r).get("holdId")))) {
                continue;
            }
            throw new BankingException("There is already a request awaiting approval (#" + r.getId() + ")");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMap(ApprovalRequest r) {
        try {
            return objectMapper.readValue(r.getPayload(), Map.class);
        } catch (Exception e) {
            throw new BankingException("Corrupt approval payload " + r.getId(), e);
        }
    }

    private static void requireReason(String reason) {
        if (StringUtils.isBlank(reason)) {
            throw new BankingException("A reason is required");
        }
    }
}

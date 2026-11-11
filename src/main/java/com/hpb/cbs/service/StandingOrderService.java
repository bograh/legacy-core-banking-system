package com.hpb.cbs.service;

import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.dto.StandingOrderRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.StandingOrder;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.StandingOrderRepository;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Standing orders (monthly). Each run uses the normal transfer / payment services so the same
 * checks apply as for manual payments.
 *
 * @author salvarez
 */
@Service
public class StandingOrderService {

    private static final Logger log = LoggerFactory.getLogger(StandingOrderService.class);

    private static final int MAX_FAILURES = 3;

    @Autowired
    private StandingOrderRepository standingOrderRepository;

    @Autowired
    private AccountService accountService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AuditService auditService;

    public StandingOrder create(StandingOrderRequest req) {
        Account from = accountService.getActiveAccount(req.getFromAccount());
        boolean internal = StringUtils.isNotBlank(req.getToAccount());
        if (internal == (req.getBeneficiaryId() != null)) {
            throw new BankingException("Specify either toAccount or beneficiaryId");
        }
        if (req.getDayOfMonth() < 1 || req.getDayOfMonth() > 31) {
            throw new BankingException("dayOfMonth must be 1-31");
        }
        if (req.getAmount() == null || req.getAmount().signum() <= 0) {
            throw new BankingException("Amount must be positive");
        }
        StandingOrder so = new StandingOrder();
        so.setFromAccount(from);
        if (internal) {
            accountService.findAccount(req.getToAccount());
            so.setToAccountNumber(req.getToAccount());
        } else {
            Beneficiary b = paymentService.findBeneficiary(req.getBeneficiaryId());
            if (!b.getCustomer().getId().equals(from.getCustomer().getId())) {
                throw new BankingException("Beneficiary does not belong to the account holder");
            }
            so.setBeneficiary(b);
        }
        so.setAmount(req.getAmount().setScale(2, RoundingMode.HALF_UP));
        so.setReference(req.getReference());
        so.setDayOfMonth(req.getDayOfMonth());
        LocalDate start = StringUtils.isBlank(req.getStartDate()) ? LocalDate.now() : LocalDate.parse(req.getStartDate());
        LocalDate first = runDate(YearMonth.from(start), req.getDayOfMonth());
        if (first.isBefore(start)) {
            first = runDate(YearMonth.from(start).plusMonths(1), req.getDayOfMonth());
        }
        so.setNextRunDate(first);
        if (StringUtils.isNotBlank(req.getEndDate())) {
            so.setEndDate(LocalDate.parse(req.getEndDate()));
        }
        so.setCreatedBy(SecurityUtils.currentUsername());
        so = standingOrderRepository.save(so);
        auditService.log("STANDING_ORDER_CREATED", "ACCOUNT", from.getId(),
                "SO " + so.getId() + " " + so.getAmount() + " monthly on day " + so.getDayOfMonth());
        return so;
    }

    public StandingOrder cancel(StandingOrder so) {
        so.setStatus(StandingOrder.CANCELLED);
        auditService.log("STANDING_ORDER_CANCELLED", "ACCOUNT", so.getFromAccount().getId(), "SO " + so.getId());
        return standingOrderRepository.save(so);
    }

    public List<StandingOrder> due(LocalDate today) {
        return standingOrderRepository.findByStatusAndNextRunDateLessThanEqual(StandingOrder.ACTIVE, today);
    }

    /**
     * Executes one standing order. Deliberately not transactional: the transfer/payment runs in its
     * own transaction so a failed payment doesn't roll back the failure counter.
     */
    public void execute(StandingOrder so, LocalDate today) {
        try {
            if (so.getToAccountNumber() != null) {
                TransferRequest tr = new TransferRequest(so.getFromAccount().getAccountNumber(),
                        so.getToAccountNumber(), so.getAmount());
                tr.setRemarks(so.getReference() == null ? "Standing order " + so.getId() : so.getReference());
                transferService.transfer(tr);
            } else {
                ExternalPaymentRequest pr = new ExternalPaymentRequest();
                pr.setRequestId("SO-" + so.getId() + "-" + so.getNextRunDate());
                pr.setFromAccount(so.getFromAccount().getAccountNumber());
                pr.setBeneficiaryId(so.getBeneficiary().getId());
                pr.setAmount(so.getAmount());
                pr.setReference(so.getReference());
                pr.setPreAuthorised(true);
                paymentService.sendExternal(pr, "standing-order");
            }
            so.setLastRunDate(today);
            so.setFailureCount(0);
        } catch (BankingException e) {
            so.setFailureCount(so.getFailureCount() + 1);
            log.warn("Standing order {} failed ({}): {}", so.getId(), so.getFailureCount(), e.getMessage());
            if (so.getFailureCount() >= MAX_FAILURES) {
                so.setStatus(StandingOrder.FAILED);
            }
        }
        so.setNextRunDate(runDate(YearMonth.from(so.getNextRunDate()).plusMonths(1), so.getDayOfMonth()));
        if (so.getEndDate() != null && so.getNextRunDate().isAfter(so.getEndDate())
                && StandingOrder.ACTIVE.equals(so.getStatus())) {
            so.setStatus(StandingOrder.COMPLETED);
        }
        standingOrderRepository.save(so);
    }

    static LocalDate runDate(YearMonth ym, int dayOfMonth) {
        return ym.atDay(Math.min(dayOfMonth, ym.lengthOfMonth()));
    }

    public StandingOrder find(Long id) {
        return standingOrderRepository.findById(id).orElseThrow(() -> new BankingException("Standing order not found"));
    }

    public List<StandingOrder> forUser(String username) {
        return standingOrderRepository.findByFromAccountCustomerUsername(username);
    }

    public List<StandingOrder> all() {
        return standingOrderRepository.findAll();
    }

    public BigDecimal monthlyCommitment(String username) {
        BigDecimal total = BigDecimal.ZERO;
        for (StandingOrder so : forUser(username)) {
            if (StandingOrder.ACTIVE.equals(so.getStatus())) {
                total = total.add(so.getAmount());
            }
        }
        return total;
    }

    // ------------------------------------------------- customer changes (CBS-2491)

    public StandingOrder pause(StandingOrder so) {
        if (!StandingOrder.ACTIVE.equals(so.getStatus())) {
            throw new BankingException("Only active standing orders can be paused");
        }
        so.setStatus(StandingOrder.PAUSED);
        auditService.log("STANDING_ORDER_PAUSED", "ACCOUNT", so.getFromAccount().getId(), "SO " + so.getId());
        return standingOrderRepository.save(so);
    }

    /**
     * Payments missed while paused are not made up; the order picks up from its next run date.
     */
    public StandingOrder resume(StandingOrder so) {
        if (!StandingOrder.PAUSED.equals(so.getStatus())) {
            throw new BankingException("Standing order " + so.getId() + " is not paused");
        }
        LocalDate today = LocalDate.now();
        LocalDate next = runDate(YearMonth.from(today), so.getDayOfMonth());
        if (next.isBefore(today)) {
            next = runDate(YearMonth.from(today).plusMonths(1), so.getDayOfMonth());
        }
        so.setNextRunDate(next);
        so.setFailureCount(0);
        so.setStatus(so.getEndDate() != null && next.isAfter(so.getEndDate()) ? StandingOrder.COMPLETED
                : StandingOrder.ACTIVE);
        auditService.log("STANDING_ORDER_RESUMED", "ACCOUNT", so.getFromAccount().getId(),
                "SO " + so.getId() + " next run " + next);
        return standingOrderRepository.save(so);
    }

    public StandingOrder amend(StandingOrder so, BigDecimal amount, Integer dayOfMonth, String endDate) {
        if (StandingOrder.CANCELLED.equals(so.getStatus()) || StandingOrder.COMPLETED.equals(so.getStatus())) {
            throw new BankingException("Standing order " + so.getId() + " is " + so.getStatus());
        }
        StringBuilder changes = new StringBuilder();
        if (amount != null) {
            if (amount.signum() <= 0) {
                throw new BankingException("Amount must be positive");
            }
            changes.append(" amount ").append(so.getAmount()).append("->").append(amount);
            so.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        }
        if (dayOfMonth != null && dayOfMonth != so.getDayOfMonth()) {
            if (dayOfMonth < 1 || dayOfMonth > 31) {
                throw new BankingException("dayOfMonth must be 1-31");
            }
            changes.append(" day ").append(so.getDayOfMonth()).append("->").append(dayOfMonth);
            so.setDayOfMonth(dayOfMonth);
            LocalDate today = LocalDate.now();
            LocalDate next = runDate(YearMonth.from(so.getNextRunDate()), dayOfMonth);
            if (next.isBefore(today)) {
                next = runDate(YearMonth.from(today).plusMonths(1), dayOfMonth);
            }
            so.setNextRunDate(next);
        }
        if (endDate != null) {
            so.setEndDate(StringUtils.isBlank(endDate) ? null : LocalDate.parse(endDate));
            changes.append(" end ").append(so.getEndDate());
        }
        auditService.log("STANDING_ORDER_AMENDED", "ACCOUNT", so.getFromAccount().getId(), "SO " + so.getId() + changes);
        return standingOrderRepository.save(so);
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.entity.TellerTill;
import com.hpb.cbs.entity.TillMovement;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.TellerTillRepository;
import com.hpb.cbs.repository.TillMovementRepository;
import com.hpb.cbs.util.MoneyUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * Teller tills (CBS-2398). Branch cash deposits and withdrawals are recorded against the open till
 * of the teller who handles the cash. At close the teller declares the counted cash; any variance
 * is journalled to GL 5900 (cash over / short).
 *
 * Phase 1 records only: with {@code cbs.tills.enforce=false} cash is still accepted when the teller
 * has no open till (a warning is logged). Phase 2 switches enforcement on branch by branch.
 *
 * @author rkumar
 * @since 4.8.0 (CBS-2398)
 */
@Service
public class TillService {

    private static final Logger log = LoggerFactory.getLogger(TillService.class);

    @Autowired
    private TellerTillRepository tillRepository;

    @Autowired
    private TillMovementRepository movementRepository;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @Autowired
    private BusinessCalendar calendar;

    @Autowired
    private AuditService auditService;

    @Value("${cbs.tills.enforce:false}")
    private boolean enforce;

    @Value("${cbs.tills.variance-alert:100.00}")
    private BigDecimal varianceAlert;

    @Transactional
    public TellerTill open(String tillCode, BigDecimal openingCash) {
        String user = SecurityUtils.currentUsername();
        if (tillCode == null || !tillCode.matches("\\d{3}-T\\d{2}")) {
            throw new BankingException("Till code must look like 101-T03");
        }
        if (openingCash == null || openingCash.signum() < 0) {
            throw new BankingException("Opening cash is required");
        }
        if (tillRepository.findFirstByTellerUsernameAndStatus(user, TellerTill.OPEN) != null) {
            throw new BankingException("You already have an open till");
        }
        LocalDate today = calendar.today();
        if (tillRepository.existsByTillCodeAndBusinessDate(tillCode, today)) {
            throw new BankingException("Till " + tillCode + " has already been used today");
        }
        TellerTill till = new TellerTill();
        till.setTillCode(tillCode);
        till.setBranchCode(tillCode.substring(0, 3));
        till.setTellerUsername(user);
        till.setBusinessDate(today);
        till.setOpeningCash(MoneyUtil.scale(openingCash));
        till.setOpenedAt(LocalDateTime.now());
        till = tillRepository.save(till);
        auditService.log("TILL_OPENED", "TILL", till.getId(), tillCode + " opened by " + user + " with " + till.getOpeningCash());
        return till;
    }

    /**
     * Records customer cash handled by the current user. Called by the teller cash operations.
     */
    @Transactional
    public void recordCash(String movementType, BigDecimal amount, String reference) {
        String user = SecurityUtils.currentUsername();
        TellerTill till = tillRepository.findFirstByTellerUsernameAndStatus(user, TellerTill.OPEN);
        if (till == null) {
            if (enforce) {
                throw new BankingException("No open till for " + user + ". Open your till before handling cash.");
            }
            log.warn("{} {} ({}) by {} not recorded against a till", movementType, amount, reference, user);
            return;
        }
        addMovement(till, movementType, amount, reference, user);
    }

    @Transactional
    public TellerTill vaultTransfer(String direction, BigDecimal amount, String reference) {
        if (!MoneyUtil.isPositive(amount)) {
            throw new BankingException("Amount must be positive");
        }
        String type = "IN".equalsIgnoreCase(direction) ? TillMovement.VAULT_IN
                : "OUT".equalsIgnoreCase(direction) ? TillMovement.VAULT_OUT : null;
        if (type == null) {
            throw new BankingException("Direction must be IN (from vault) or OUT (to vault)");
        }
        TellerTill till = myOpenTill();
        if (TillMovement.VAULT_OUT.equals(type) && till.getExpectedCash().compareTo(amount) < 0) {
            throw new BankingException("Till does not hold " + amount);
        }
        addMovement(till, type, MoneyUtil.scale(amount), reference == null ? "Vault" : reference,
                SecurityUtils.currentUsername());
        return till;
    }

    private void addMovement(TellerTill till, String type, BigDecimal amount, String reference, String user) {
        TillMovement m = new TillMovement();
        m.setTillId(till.getId());
        m.setMovementType(type);
        m.setAmount(amount);
        m.setReference(reference);
        m.setCreatedAt(LocalDateTime.now());
        m.setCreatedBy(user);
        movementRepository.save(m);
        if (TillMovement.CASH_IN.equals(type)) {
            till.setCashIn(till.getCashIn().add(amount));
        } else if (TillMovement.CASH_OUT.equals(type)) {
            till.setCashOut(till.getCashOut().add(amount));
        } else if (TillMovement.VAULT_IN.equals(type)) {
            till.setVaultIn(till.getVaultIn().add(amount));
        } else {
            till.setVaultOut(till.getVaultOut().add(amount));
        }
        tillRepository.save(till);
    }

    @Transactional
    public TellerTill close(BigDecimal declaredCash) {
        if (declaredCash == null || declaredCash.signum() < 0) {
            throw new BankingException("Declared cash is required");
        }
        TellerTill till = myOpenTill();
        BigDecimal declared = MoneyUtil.scale(declaredCash);
        BigDecimal variance = declared.subtract(till.getExpectedCash());
        till.setDeclaredCash(declared);
        till.setVariance(variance);
        till.setStatus(TellerTill.CLOSED);
        till.setClosedAt(LocalDateTime.now());
        till.setClosedBy(SecurityUtils.currentUsername());
        tillRepository.save(till);
        if (variance.signum() != 0) {
            generalLedgerService.postTillVariance(till.getBusinessDate(), variance, till.getTillCode());
        }
        auditService.log("TILL_CLOSED", "TILL", till.getId(), till.getTillCode() + " expected "
                + till.getExpectedCash() + " declared " + declared + " variance " + variance);
        if (variance.abs().compareTo(varianceAlert) >= 0) {
            log.warn("Till {} ({}) closed with variance {}", till.getTillCode(), till.getTellerUsername(), variance);
        }
        return till;
    }

    public TellerTill currentTill() {
        return tillRepository.findFirstByTellerUsernameAndStatus(SecurityUtils.currentUsername(), TellerTill.OPEN);
    }

    private TellerTill myOpenTill() {
        TellerTill till = currentTill();
        if (till == null) {
            throw new BankingException("You do not have an open till");
        }
        return till;
    }

    public List<TillMovement> movements(TellerTill till) {
        if (till == null) {
            return Collections.emptyList();
        }
        return movementRepository.findByTillIdOrderByCreatedAtAsc(till.getId());
    }

    public List<TellerTill> tillsFor(LocalDate date) {
        return tillRepository.findByBusinessDateOrderByTillCode(date);
    }

    public List<TellerTill> leftOpenBefore(LocalDate date) {
        return tillRepository.findByStatusAndBusinessDateBefore(TellerTill.OPEN, date);
    }
}

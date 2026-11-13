package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.entity.ChequeDeposit;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.ChequeDepositRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.LedgerUtil;
import com.hpb.cbs.util.MoneyUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * Cheque deposits (CBS-2506). The account is credited when the cheque is paid in and the amount is
 * held until the clearing period has passed. Drawee banks return unpaid cheques through the clearing
 * house on the third business day after presentment.
 *
 * Clearing is simulated: cheques drawn on an account number ending in 000 come back unpaid
 * ("R01 Insufficient funds"), like the payments simulator.
 *
 * @author rkumar
 * @since 4.10
 */
@Service
public class ChequeService {

    private static final Logger log = LoggerFactory.getLogger(ChequeService.class);

    public static final BigDecimal RETURNED_CHEQUE_FEE = new BigDecimal("15.00");
    private static final int RETURN_BUSINESS_DAYS = 3;

    @Value("${cbs.cheques.clearing-days:3}")
    private int clearingDays;

    @Autowired
    private ChequeDepositRepository chequeRepository;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private HoldService holdService;

    @Autowired
    private BusinessCalendar calendar;

    @Autowired
    private AuditService auditService;

    @Transactional
    public ChequeDeposit deposit(String accountNumber, BigDecimal amount, String drawerBankCode,
                                 String drawerAccount, String chequeNumber) {
        Account account = accountService.getActiveAccount(accountNumber);
        if (!MoneyUtil.isPositive(amount)) {
            throw new BankingException("Cheque amount must be positive");
        }
        if (!PaymentService.isValidRoutingNumber(drawerBankCode)) {
            throw new BankingException("Invalid routing number on the cheque");
        }
        if (PaymentService.HPB_ROUTING.equals(drawerBankCode)) {
            throw new BankingException("HPB cheques are paid by transfer from the drawer's account");
        }
        if (StringUtils.isBlank(drawerAccount)) {
            throw new BankingException("Enter the account number printed on the cheque");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        LocalDate today = calendar.today();
        LocalDate clearDate = today.plusDays(clearingDays);

        account.setBalance(account.getBalance().add(amount));
        accountDao.save(account);
        String description = "Cheque " + StringUtils.defaultString(chequeNumber) + " drawn on " + drawerBankCode;
        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.CHEQUE_DEPOSIT, amount, description,
                Constants.CHANNEL_BRANCH));

        AccountHold hold = new AccountHold();
        hold.setAccount(account);
        hold.setAmount(amount);
        hold.setHoldType(AccountHold.TYPE_CHEQUE);
        hold.setReason("Uncleared cheque " + StringUtils.defaultString(chequeNumber));
        hold.setPlacedBy(SecurityUtils.currentUsername());
        hold.setPlacedAt(new Date());
        hold.setExpiryDate(DateUtil.fromLocalDate(clearDate));
        hold = accountHoldDao.save(hold);

        ChequeDeposit c = new ChequeDeposit();
        c.setChequeRef("CHQ" + LedgerUtil.randomDigits(10));
        c.setAccount(account);
        c.setAmount(amount);
        c.setDrawerBankCode(drawerBankCode);
        c.setDrawerAccount(drawerAccount.trim());
        c.setChequeNumber(StringUtils.trimToNull(chequeNumber));
        c.setDepositedAt(new Date());
        c.setDepositedBy(SecurityUtils.currentUsername());
        c.setClearDate(clearDate);
        c.setHoldId(hold.getId());
        c = chequeRepository.save(c);
        auditService.log("CHEQUE_DEPOSITED", "ACCOUNT", account.getId(),
                c.getChequeRef() + " " + amount + " clears " + clearDate);
        return c;
    }

    /**
     * Daily: apply returns that have arrived, then release the holds on cheques whose clearing
     * period has passed.
     */
    @Transactional
    public int processClearing(LocalDate today) {
        int changed = 0;
        for (ChequeDeposit c : chequeRepository.findByStatusIn(Arrays.asList(ChequeDeposit.DEPOSITED, ChequeDeposit.CLEARED))) {
            if (c.getDrawerAccount().endsWith("000") && !today.isBefore(returnDate(c))) {
                returnUnpaid(c, "R01 Insufficient funds");
                changed++;
            }
        }
        for (ChequeDeposit c : chequeRepository.findByStatusIn(Arrays.asList(ChequeDeposit.DEPOSITED))) {
            if (!today.isBefore(c.getClearDate())) {
                releaseHold(c);
                c.setStatus(ChequeDeposit.CLEARED);
                c.setClearedAt(new Date());
                chequeRepository.save(c);
                changed++;
            }
        }
        if (changed > 0) {
            log.info("Cheque clearing for {}: {} cheques updated", today, changed);
        }
        return changed;
    }

    /** a return advised by the drawee bank, entered by back office */
    @Transactional
    public ChequeDeposit returnCheque(String chequeRef, String reason) {
        ChequeDeposit c = find(chequeRef);
        if (ChequeDeposit.RETURNED.equals(c.getStatus())) {
            throw new BankingException("Cheque " + chequeRef + " was already returned");
        }
        returnUnpaid(c, StringUtils.isBlank(reason) ? "Returned unpaid" : reason);
        return c;
    }

    private void returnUnpaid(ChequeDeposit c, String reason) {
        releaseHold(c);
        Account account = c.getAccount();
        account.setBalance(account.getBalance().subtract(c.getAmount()));
        accountDao.save(account);
        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.CHEQUE_RETURN, c.getAmount(),
                "Returned cheque " + StringUtils.defaultString(c.getChequeNumber()) + " (" + reason + ")",
                Constants.CHANNEL_BATCH));
        account.setBalance(account.getBalance().subtract(RETURNED_CHEQUE_FEE));
        accountDao.save(account);
        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.FEE, RETURNED_CHEQUE_FEE,
                "Returned cheque fee", Constants.CHANNEL_BATCH));
        c.setStatus(ChequeDeposit.RETURNED);
        c.setReturnedAt(new Date());
        c.setReturnReason(reason.length() > 100 ? reason.substring(0, 100) : reason);
        chequeRepository.save(c);
        auditService.log("CHEQUE_RETURNED", "ACCOUNT", account.getId(), c.getChequeRef() + " " + c.getAmount() + " " + reason);
    }

    private void releaseHold(ChequeDeposit c) {
        if (c.getHoldId() == null) {
            return;
        }
        AccountHold hold = accountHoldDao.findById(c.getHoldId()).orElse(null);
        if (hold != null && "ACTIVE".equals(hold.getStatus())) {
            holdService.release(hold.getId());
        }
    }

    LocalDate returnDate(ChequeDeposit c) {
        LocalDate d = DateUtil.toLocalDate(c.getDepositedAt());
        for (int i = 0; i < RETURN_BUSINESS_DAYS; i++) {
            d = calendar.nextBusinessDay(d);
        }
        return d;
    }

    public ChequeDeposit find(String chequeRef) {
        ChequeDeposit c = chequeRepository.findByChequeRef(chequeRef);
        if (c == null) {
            throw new BankingException("Cheque not found: " + chequeRef);
        }
        return c;
    }

    public List<ChequeDeposit> recent() {
        return chequeRepository.findTop100ByOrderByDepositedAtDesc();
    }

    public List<ChequeDeposit> forAccount(Account account) {
        return chequeRepository.findByAccountIdOrderByDepositedAtDesc(account.getId());
    }
}

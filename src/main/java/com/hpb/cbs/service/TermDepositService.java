package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TermDepositDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.TermDepositRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.exception.InsufficientFundsException;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.LedgerUtil;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fixed term deposits.
 *
 * @author j.okafor
 * @since 3.3 (CBS-1610)
 */
@Service
public class TermDepositService {

    private static final Logger LOG = Logger.getLogger(TermDepositService.class);

    /** term (months) -> annual rate. TODO: move to a rate table maintained by Treasury */
    public static final Map<Integer, BigDecimal> RATE_CARD;

    static {
        Map<Integer, BigDecimal> m = new LinkedHashMap<Integer, BigDecimal>();
        m.put(3, new BigDecimal("0.0300"));
        m.put(6, new BigDecimal("0.0375"));
        m.put(12, new BigDecimal("0.0450"));
        m.put(24, new BigDecimal("0.0500"));
        RATE_CARD = Collections.unmodifiableMap(m);
    }

    @Autowired
    private TermDepositDao termDepositDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AuditService auditService;

    @Transactional
    public TermDeposit open(TermDepositRequest req) {
        Account account = accountService.getActiveAccount(req.getAccountNumber());
        BigDecimal amount = req.getAmount() == null ? BigDecimal.ZERO : req.getAmount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(Constants.TD_MINIMUM) < 0) {
            throw new BankingException("Minimum term deposit is " + Constants.TD_MINIMUM);
        }
        BigDecimal rate = RATE_CARD.get(req.getTermMonths());
        if (rate == null) {
            throw new BankingException("Available terms: " + RATE_CARD.keySet());
        }
        if (accountService.getAvailableBalance(account).compareTo(amount) < 0) {
            throw new InsufficientFundsException(account.getAccountNumber());
        }

        account.setBalance(account.getBalance().subtract(amount));
        accountDao.save(account);

        TermDeposit td = new TermDeposit();
        td.setDepositNumber("TD" + LedgerUtil.randomDigits(8));
        td.setCustomer(account.getCustomer());
        td.setPayoutAccount(account);
        td.setPrincipal(amount);
        td.setAnnualRate(rate);
        td.setTermMonths(req.getTermMonths());
        td.setStartDate(DateUtil.startOfDay(new Date()));
        td.setMaturityDate(addMonths(td.getStartDate(), req.getTermMonths()));
        td.setAutoRenew(req.isAutoRenew());
        td = termDepositDao.save(td);

        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.TD_OPEN, amount,
                "Term deposit " + td.getDepositNumber() + " (" + req.getTermMonths() + "m @ " + rate + ")",
                Constants.CHANNEL_BRANCH));
        auditService.log("TD_OPENED", "TERM_DEPOSIT", td.getId(), td.getDepositNumber() + " " + amount);
        return td;
    }

    /**
     * Early withdrawal: interest for elapsed days at the contract rate minus the penalty.
     */
    @Transactional
    public TermDeposit breakEarly(String depositNumber) {
        TermDeposit td = find(depositNumber);
        if (!TermDeposit.STATUS_ACTIVE.equals(td.getStatus())) {
            throw new BankingException("Term deposit " + depositNumber + " is not active");
        }
        long days = daysBetween(td.getStartDate(), DateUtil.startOfDay(new Date()));
        BigDecimal rate = td.getAnnualRate().subtract(Constants.TD_EARLY_BREAK_PENALTY_RATE).max(BigDecimal.ZERO);
        BigDecimal interest = simpleInterest(td.getPrincipal(), rate, days);
        payout(td, interest, TermDeposit.STATUS_BROKEN);
        return td;
    }

    /**
     * Called by the nightly maturity job.
     *
     * @return number of deposits processed
     */
    @Transactional
    public int processMaturities(Date runDate) {
        Date today = DateUtil.startOfDay(runDate);
        List<TermDeposit> due = termDepositDao.findByStatusAndMaturityDate(TermDeposit.STATUS_ACTIVE, today);
        for (TermDeposit td : due) {
            BigDecimal interest = simpleInterest(td.getPrincipal(), td.getAnnualRate(),
                    daysBetween(td.getStartDate(), td.getMaturityDate()));
            payout(td, interest, TermDeposit.STATUS_MATURED);
            if (Boolean.TRUE.equals(td.getAutoRenew()) && RATE_CARD.containsKey(td.getTermMonths())) {
                TermDepositRequest renew = new TermDepositRequest();
                renew.setAccountNumber(td.getPayoutAccount().getAccountNumber());
                renew.setAmount(td.getPrincipal().add(interest));
                renew.setTermMonths(td.getTermMonths());
                renew.setAutoRenew(true);
                TermDeposit renewed = open(renew);
                LOG.info("Term deposit " + td.getDepositNumber() + " renewed as " + renewed.getDepositNumber());
            }
        }
        LOG.info("Maturity run for " + DateUtil.format(today) + ": " + due.size() + " deposits");
        return due.size();
    }

    private void payout(TermDeposit td, BigDecimal interest, String finalStatus) {
        Account account = td.getPayoutAccount();
        BigDecimal total = td.getPrincipal().add(interest);
        account.setBalance(account.getBalance().add(total));
        accountDao.save(account);
        transactionDao.save(LedgerUtil.newEntry(account, TransactionType.TD_PAYOUT, total,
                "Term deposit " + td.getDepositNumber() + " payout (interest " + interest + ")", Constants.CHANNEL_BATCH));
        td.setStatus(finalStatus);
        td.setInterestPaid(interest);
        td.setClosedDate(new Date());
        termDepositDao.save(td);
        auditService.log("TD_" + finalStatus, "TERM_DEPOSIT", td.getId(),
                td.getDepositNumber() + " paid " + total + " to " + account.getAccountNumber());
    }

    static BigDecimal simpleInterest(BigDecimal principal, BigDecimal annualRate, long days) {
        return principal.multiply(annualRate).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(Constants.DAYS_IN_YEAR), 2, RoundingMode.DOWN);
    }

    static long daysBetween(Date from, Date to) {
        return Math.round((to.getTime() - from.getTime()) / 86400000.0);
    }

    private static Date addMonths(Date date, int months) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.add(Calendar.MONTH, months);
        return cal.getTime();
    }

    public TermDeposit find(String depositNumber) {
        TermDeposit td = termDepositDao.findByDepositNumber(depositNumber);
        if (td == null) {
            throw new BankingException("Term deposit not found: " + depositNumber);
        }
        return td;
    }

    public List<TermDeposit> forUser(String username) {
        return termDepositDao.findByCustomerUsername(username);
    }

    public List<TermDeposit> forCustomer(Long customerId) {
        return termDepositDao.findByCustomerId(customerId);
    }

    public List<TermDeposit> all() {
        return termDepositDao.findAll();
    }

    // ------------------------------------------------------ customer servicing (CBS-2497)

    /** what breaking the deposit today would pay out, before the request goes for approval */
    public Map<String, BigDecimal> breakQuote(TermDeposit td) {
        long days = daysBetween(td.getStartDate(), DateUtil.startOfDay(new Date()));
        BigDecimal rate = td.getAnnualRate().subtract(Constants.TD_EARLY_BREAK_PENALTY_RATE).max(BigDecimal.ZERO);
        BigDecimal interest = simpleInterest(td.getPrincipal(), rate, days);
        Map<String, BigDecimal> m = new LinkedHashMap<String, BigDecimal>();
        m.put("principal", td.getPrincipal());
        m.put("rate", rate);
        m.put("interest", interest);
        m.put("interestAtMaturity", simpleInterest(td.getPrincipal(), td.getAnnualRate(),
                daysBetween(td.getStartDate(), td.getMaturityDate())));
        m.put("total", td.getPrincipal().add(interest));
        return m;
    }

    /** what happens at maturity: renew for the same term, or pay out to the given account */
    @Transactional
    public TermDeposit setMaturityInstruction(String depositNumber, boolean autoRenew, String payoutAccountNumber) {
        TermDeposit td = find(depositNumber);
        if (!TermDeposit.STATUS_ACTIVE.equals(td.getStatus())) {
            throw new BankingException("Term deposit " + depositNumber + " is not active");
        }
        if (payoutAccountNumber != null && !payoutAccountNumber.equals(td.getPayoutAccount().getAccountNumber())) {
            Account account = accountService.getActiveAccount(payoutAccountNumber);
            if (account.getCustomer() == null || !account.getCustomer().getId().equals(td.getCustomer().getId())) {
                throw new BankingException("Pay out to one of the depositor's own accounts");
            }
            td.setPayoutAccount(account);
        }
        if (autoRenew && !RATE_CARD.containsKey(td.getTermMonths())) {
            throw new BankingException("A " + td.getTermMonths() + "-month term is no longer offered for renewal");
        }
        td.setAutoRenew(autoRenew);
        auditService.log("TD_INSTRUCTION", "TERM_DEPOSIT", td.getId(), td.getDepositNumber()
                + (autoRenew ? " renew" : " pay out") + " to " + td.getPayoutAccount().getAccountNumber());
        return termDepositDao.save(td);
    }
}

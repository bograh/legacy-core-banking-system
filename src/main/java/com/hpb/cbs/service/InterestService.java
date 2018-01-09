package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.InterestRun;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.repository.InterestRunRepository;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.InterestCalculator;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * Month-end interest posting for savings accounts.
 *
 * @author j.okafor
 * @since 2.4
 */
@Service
public class InterestService {

    private static final Logger log = LoggerFactory.getLogger(InterestService.class);

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private InterestRunRepository interestRunRepository;

    @Autowired
    private AuditService auditService;

    /**
     * Posts interest for the month that has just ended.
     *
     * @return the run record, or null if the period was already processed
     */
    @Transactional
    public InterestRun runMonthlyInterest() {
        Date runDate = new Date();
        String period = DateUtil.previousPeriod(runDate);
        int days = DateUtil.daysInMonth(runDate);

        if (!interestRunRepository.findByPeriod(period).isEmpty()) {
            log.warn("Interest for period {} already posted, skipping", period);
            return null;
        }

        InterestRun run = new InterestRun();
        run.setPeriod(period);
        run.setStartedAt(LocalDateTime.now());
        run.setTriggeredBy(SecurityUtils.currentUsername());

        List<Account> accounts = accountDao.findByAccountTypeAndStatus(AccountType.SAVINGS, Account.STATUS_ACTIVE);
        log.info("Posting interest for {} ({} days) on {} savings accounts", period, days, accounts.size());

        BigDecimal total = BigDecimal.ZERO;
        int processed = 0;
        for (Account account : accounts) {
            double rate = account.getInterestRate() == null ? 0.0 : account.getInterestRate();
            BigDecimal interest = InterestCalculator.monthlyInterest(account.getBalance(), rate, days);
            if (interest.signum() <= 0) {
                continue;
            }
            accountDao.creditInterest(account.getId(), interest, runDate);

            AccountTransaction t = new AccountTransaction();
            t.setAccount(account);
            t.setTxnType(TransactionType.INTEREST);
            t.setAmount(interest);
            t.setBalanceAfter(account.getBalance().add(interest));
            t.setDescription("Interest " + period);
            t.setReference("INT" + period.replace("-", "") + account.getId());
            t.setCreatedAt(runDate);
            t.setCreatedBy(Constants.SYSTEM_USER);
            t.setChannel(Constants.CHANNEL_BATCH);
            transactionDao.save(t);

            total = total.add(interest);
            processed++;
        }

        run.setAccountsProcessed(processed);
        run.setTotalInterest(total);
        run.setCompletedAt(LocalDateTime.now());
        interestRunRepository.save(run);

        auditService.log("INTEREST_RUN", "INTEREST_RUN", run.getId(),
                "Period " + period + ": " + processed + " accounts, total " + total);
        log.info("Interest run {} complete: {} accounts, total {}", period, processed, total);
        return run;
    }

    public List<InterestRun> recentRuns() {
        return interestRunRepository.findTop12ByOrderByStartedAtDesc();
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.AmlAlert;
import com.hpb.cbs.repository.AmlAlertRepository;
import com.hpb.cbs.util.Constants;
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
 * Basic cash monitoring rules. The real transaction monitoring system (vendor) receives a nightly
 * extract; these alerts are for same-day branch review only.
 *
 * @author jokafor
 * @since 4.4.2 (IA-2021-07)
 */
@Service
public class AmlService {

    private static final Logger log = LoggerFactory.getLogger(AmlService.class);

    private static final int STRUCTURING_MIN_DEPOSITS = 3;
    private static final long WINDOW_MILLIS = 24L * 60 * 60 * 1000;

    @Autowired
    private AmlAlertRepository amlAlertRepository;

    @Autowired
    private TransactionDao transactionDao;

    public void screenCashDeposit(Account account, AccountTransaction txn) {
        if (!Constants.CHANNEL_BRANCH.equals(txn.getChannel())) {
            return;
        }
        if (txn.getAmount().compareTo(Constants.LARGE_CASH_THRESHOLD) >= 0) {
            raise(account, AmlAlert.RULE_LARGE_CASH, txn.getAmount(),
                    "Cash deposit " + txn.getReference() + " at or above reporting threshold");
            return;
        }
        Date since = new Date(System.currentTimeMillis() - WINDOW_MILLIS);
        long count = transactionDao.countCashDepositsSince(account.getId(), since);
        BigDecimal total = transactionDao.sumCashDepositsSince(account.getId(), since);
        if (count >= STRUCTURING_MIN_DEPOSITS && total.compareTo(Constants.LARGE_CASH_THRESHOLD) >= 0) {
            raise(account, AmlAlert.RULE_STRUCTURING, total,
                    count + " cash deposits totalling " + total + " in 24h (latest " + txn.getReference() + ")");
        }
    }

    public void screenCashWithdrawal(Account account, AccountTransaction txn) {
        if (txn.getAmount().compareTo(Constants.LARGE_CASH_THRESHOLD) >= 0) {
            raise(account, AmlAlert.RULE_LARGE_CASH, txn.getAmount(),
                    "Cash withdrawal " + txn.getReference() + " at or above reporting threshold");
        }
    }

    private void raise(Account account, String rule, BigDecimal amount, String details) {
        AmlAlert alert = new AmlAlert();
        alert.setAccountNumber(account.getAccountNumber());
        alert.setRule(rule);
        alert.setAmount(amount);
        alert.setDetails(details);
        alert.setCreatedAt(LocalDateTime.now());
        amlAlertRepository.save(alert);
        log.warn("AML alert {} on {}: {}", rule, account.getAccountNumber(), details);
    }

    public List<AmlAlert> openAlerts() {
        return amlAlertRepository.findByStatusOrderByCreatedAtDesc("OPEN");
    }

    public List<AmlAlert> recentAlerts() {
        return amlAlertRepository.findTop100ByOrderByCreatedAtDesc();
    }

    @Transactional
    public AmlAlert review(Long id, String outcome) {
        AmlAlert alert = amlAlertRepository.findById(id)
                .orElseThrow(() -> new com.hpb.cbs.exception.BankingException("Alert not found: " + id));
        if (!"CLEARED".equals(outcome) && !"ESCALATED".equals(outcome)) {
            throw new com.hpb.cbs.exception.BankingException("Outcome must be CLEARED or ESCALATED");
        }
        alert.setStatus(outcome);
        alert.setReviewedBy(SecurityUtils.currentUsername());
        alert.setReviewedAt(LocalDateTime.now());
        return amlAlertRepository.save(alert);
    }
}

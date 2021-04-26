package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.FeeSchedule;
import com.hpb.cbs.util.LedgerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;

/**
 * Monthly account fees on current accounts: maintenance fee (waived above the minimum balance)
 * and a per-item charge for customer transactions beyond the free allowance.
 *
 * @author jokafor
 * @since 4.4 (CBS-1932)
 */
@Service
public class FeeService {

    private static final Logger log = LoggerFactory.getLogger(FeeService.class);

    private static final BigDecimal WAIVER_BALANCE = new BigDecimal("1000");
    private static final BigDecimal PER_ITEM_FEE = new BigDecimal("0.50");

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private FeeSchedule feeSchedule;

    @Transactional
    public int chargeMonthlyFees(Date runDate) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(DateUtil.startOfDay(runDate));
        cal.set(Calendar.DAY_OF_MONTH, 1);
        Date periodEnd = cal.getTime();
        cal.add(Calendar.MONTH, -1);
        Date periodStart = cal.getTime();
        String period = DateUtil.previousPeriod(runDate);

        int charged = 0;
        for (Account a : accountDao.findByAccountTypeAndStatus(AccountType.CURRENT, Account.STATUS_ACTIVE)) {
            BigDecimal fee = BigDecimal.ZERO;
            if (a.getBalance().compareTo(WAIVER_BALANCE) < 0) {
                fee = fee.add(feeSchedule.getMonthlyMaintenanceFee());
            }
            long items = transactionDao.countByAccountIdAndCreatedAtBetweenAndChannelIn(a.getId(), periodStart,
                    periodEnd, Arrays.asList(Constants.CHANNEL_BRANCH, Constants.CHANNEL_API));
            long excess = items - feeSchedule.getFreeTransactionsPerMonth();
            if (excess > 0) {
                fee = fee.add(PER_ITEM_FEE.multiply(BigDecimal.valueOf(excess)));
            }
            if (fee.signum() > 0) {
                a.setBalance(a.getBalance().subtract(fee));
                accountDao.save(a);
                transactionDao.save(LedgerUtil.newEntry(a, TransactionType.FEE, fee,
                        "Monthly account fee " + period, Constants.CHANNEL_BATCH));
                charged++;
            }
        }
        log.info("Monthly fees for {} charged on {} accounts", period, charged);
        return charged;
    }
}

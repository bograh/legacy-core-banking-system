package com.hpb.cbs.batch;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.Account;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Nightly dormancy report. Flagging accounts as DORMANT was descoped (CBS-1702); report only.
 */
@Component
public class DormancyCheckJob {

    private static final Logger LOG = Logger.getLogger(DormancyCheckJob.class);

    @Autowired
    private AccountDao accountDao;

    @Scheduled(cron = "${cbs.dormancy.cron:0 30 2 * * ?}")
    public void run() {
        List<Account> all = accountDao.findAll();
        int frozen = 0;
        for (Account a : all) {
            if (Account.STATUS_FROZEN.equals(a.getStatus())) {
                frozen++;
            }
        }
        LOG.info("Dormancy check: " + all.size() + " accounts, " + frozen + " frozen");
        // TODO: implement 12-month inactivity rule once compliance confirms the threshold
    }
}

package com.hpb.cbs.batch;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.service.DormancyService;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Nightly dormancy check. Flags inactive accounts DORMANT since 4.10 (CBS-2502; was report only
 * under CBS-1702). cbs.dormancy.flag-accounts=false goes back to the report.
 */
@Component
public class DormancyCheckJob {

    private static final Logger LOG = Logger.getLogger(DormancyCheckJob.class);

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private DormancyService dormancyService;

    @Value("${cbs.dormancy.flag-accounts:true}")
    private boolean flagAccounts;

    @Scheduled(cron = "${cbs.dormancy.cron:0 30 2 * * ?}")
    public void run() {
        try {
            if (flagAccounts) {
                dormancyService.flagDormant();
            }
        } catch (Exception e) {
            LOG.error("Dormancy flagging failed", e);
        }
        List<Account> all = accountDao.findAll();
        int frozen = 0;
        int dormant = 0;
        for (Account a : all) {
            if (Account.STATUS_FROZEN.equals(a.getStatus())) {
                frozen++;
            } else if (Account.STATUS_DORMANT.equals(a.getStatus())) {
                dormant++;
            }
        }
        LOG.info("Dormancy check: " + all.size() + " accounts, " + frozen + " frozen, " + dormant + " dormant");
    }
}

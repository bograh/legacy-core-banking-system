package com.hpb.cbs.batch;

import com.hpb.cbs.entity.InterestRun;
import com.hpb.cbs.service.InterestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Month-end interest job. Replaced the Quartz trigger in 3.0.
 */
@Component
public class InterestScheduler {

    private static final Logger log = LoggerFactory.getLogger(InterestScheduler.class);

    @Autowired
    private InterestService interestService;

    @Scheduled(cron = "${cbs.interest.cron:0 5 0 1 * ?}")
    public void postMonthlyInterest() {
        log.info("Month-end interest job starting");
        try {
            InterestRun run = interestService.runMonthlyInterest();
            if (run != null) {
                log.info("Month-end interest job finished: period={} accounts={}",
                        run.getPeriod(), run.getAccountsProcessed());
            }
        } catch (Exception e) {
            log.error("Month-end interest job failed", e);
        }
    }
}

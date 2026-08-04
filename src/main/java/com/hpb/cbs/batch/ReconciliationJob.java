package com.hpb.cbs.batch;

import com.hpb.cbs.service.ReconciliationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Runs after end of day so the GL movement check sees the day's journals.
 */
@Component
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    @Autowired
    private ReconciliationService reconciliationService;

    @Scheduled(cron = "${cbs.recon.cron:0 50 23 * * ?}")
    public void run() {
        try {
            reconciliationService.run(LocalDate.now());
        } catch (Exception e) {
            log.error("Daily reconciliation failed", e);
        }
    }
}

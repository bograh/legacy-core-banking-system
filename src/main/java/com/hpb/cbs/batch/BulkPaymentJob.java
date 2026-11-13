package com.hpb.cbs.batch;

import com.hpb.cbs.service.BulkPaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Pays approved bulk files (CBS-2511).
 */
@Component
public class BulkPaymentJob {

    private static final Logger log = LoggerFactory.getLogger(BulkPaymentJob.class);

    @Autowired
    private BulkPaymentService bulkPaymentService;

    @Scheduled(cron = "${cbs.bulk.cron:30 */2 * * * ?}")
    public void run() {
        try {
            bulkPaymentService.processApproved();
        } catch (Exception e) {
            log.error("Bulk payment run failed", e);
        }
    }
}

package com.hpb.cbs.batch;

import com.hpb.cbs.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Clearing house simulator (the real ACH gateway was never procured, see CBS-2010).
 */
@Component
public class ClearingJob {

    private static final Logger log = LoggerFactory.getLogger(ClearingJob.class);

    @Autowired
    private PaymentService paymentService;

    @Scheduled(cron = "${cbs.clearing.cron:0 */2 * * * ?}")
    public void run() {
        try {
            int n = paymentService.processClearing(new Date());
            if (n > 0) {
                log.info("Clearing cycle: {} payments updated", n);
            }
        } catch (Exception e) {
            log.error("Clearing cycle failed", e);
        }
    }
}

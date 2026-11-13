package com.hpb.cbs.batch;

import com.hpb.cbs.service.CustomerAlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Customer alerts (CBS-2515).
 */
@Component
public class CustomerAlertJob {

    private static final Logger log = LoggerFactory.getLogger(CustomerAlertJob.class);

    @Autowired
    private CustomerAlertService alertService;

    @Scheduled(cron = "${cbs.alerts.cron:15 * * * * ?}")
    public void run() {
        try {
            int sent = alertService.scan();
            if (sent > 0) {
                log.info("Customer alerts: {} sent", sent);
            }
        } catch (Exception e) {
            log.error("Customer alert scan failed", e);
        }
    }
}

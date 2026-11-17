package com.hpb.cbs.batch;

import com.hpb.cbs.service.FeeArrearsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Collects unpaid fees once money comes into the account (CBS-2502).
 */
@Component
public class FeeArrearsJob {

    private static final Logger log = LoggerFactory.getLogger(FeeArrearsJob.class);

    @Autowired
    private FeeArrearsService feeArrearsService;

    @Scheduled(cron = "${cbs.fees.arrears.cron:0 */30 * * * ?}")
    public void run() {
        try {
            feeArrearsService.collect();
        } catch (Exception e) {
            log.error("Fee arrears collection failed", e);
        }
    }
}

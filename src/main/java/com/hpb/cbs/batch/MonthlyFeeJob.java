package com.hpb.cbs.batch;

import com.hpb.cbs.service.FeeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class MonthlyFeeJob {

    private static final Logger log = LoggerFactory.getLogger(MonthlyFeeJob.class);

    @Autowired
    private FeeService feeService;

    @Scheduled(cron = "${cbs.fees.cron:0 15 0 1 * ?}")
    public void run() {
        try {
            feeService.chargeMonthlyFees(new Date());
        } catch (Exception e) {
            log.error("Monthly fee job failed", e);
        }
    }
}

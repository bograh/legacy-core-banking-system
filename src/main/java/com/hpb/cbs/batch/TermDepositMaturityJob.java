package com.hpb.cbs.batch;

import com.hpb.cbs.service.TermDepositService;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * Pays out (or renews) term deposits maturing today.
 */
@Component
public class TermDepositMaturityJob {

    private static final Logger LOG = Logger.getLogger(TermDepositMaturityJob.class);

    @Autowired
    private TermDepositService termDepositService;

    @Scheduled(cron = "${cbs.td.maturity.cron:0 0 1 * * ?}")
    public void run() {
        try {
            termDepositService.processMaturities(new Date());
        } catch (Exception e) {
            LOG.error("Term deposit maturity job failed", e);
        }
    }
}

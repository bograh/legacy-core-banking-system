package com.hpb.cbs.batch;

import com.hpb.cbs.service.BusinessCalendar;
import com.hpb.cbs.service.ChequeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Morning cheque clearing run (CBS-2506): returns first, then releases.
 */
@Component
public class ChequeClearingJob {

    private static final Logger log = LoggerFactory.getLogger(ChequeClearingJob.class);

    @Autowired
    private ChequeService chequeService;

    @Autowired
    private BusinessCalendar calendar;

    @Scheduled(cron = "${cbs.cheques.cron:0 0 7 * * ?}")
    public void run() {
        try {
            chequeService.processClearing(calendar.today());
        } catch (Exception e) {
            log.error("Cheque clearing failed", e);
        }
    }
}

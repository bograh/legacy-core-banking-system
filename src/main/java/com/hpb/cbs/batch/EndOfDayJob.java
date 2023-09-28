package com.hpb.cbs.batch;

import com.hpb.cbs.service.EodService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class EndOfDayJob {

    private static final Logger log = LoggerFactory.getLogger(EndOfDayJob.class);

    @Autowired
    private EodService eodService;

    @Scheduled(cron = "${cbs.eod.cron:0 30 23 * * ?}")
    public void run() {
        try {
            eodService.runEndOfDay(LocalDate.now());
        } catch (Exception e) {
            log.error("End of day failed", e);
        }
    }
}

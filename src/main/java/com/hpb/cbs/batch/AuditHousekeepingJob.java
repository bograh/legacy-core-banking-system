package com.hpb.cbs.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuditHousekeepingJob {

    private static final Logger log = LoggerFactory.getLogger(AuditHousekeepingJob.class);

    @Scheduled(cron = "${cbs.audit.housekeeping.cron:0 0 3 * * SUN}")
    public void archiveOldEntries() {
        // Archival to the reporting DB is done by the DBA team's ETL since 2021.
        // auditLogRepository.deleteByTimestampBefore(LocalDateTime.now().minusYears(7));
        log.info("Audit housekeeping: nothing to do (handled by ETL)");
    }
}

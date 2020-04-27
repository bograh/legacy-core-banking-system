package com.hpb.cbs.batch;

import com.hpb.cbs.service.LoanService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class LoanArrearsJob {

    private static final Logger log = LoggerFactory.getLogger(LoanArrearsJob.class);

    @Autowired
    private LoanService loanService;

    @Scheduled(cron = "${cbs.loans.arrears.cron:0 0 2 * * ?}")
    public void run() {
        try {
            loanService.processArrears(LocalDate.now());
        } catch (Exception e) {
            log.error("Loan arrears job failed", e);
        }
    }
}

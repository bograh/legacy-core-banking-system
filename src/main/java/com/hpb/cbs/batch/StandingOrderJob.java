package com.hpb.cbs.batch;

import com.hpb.cbs.entity.StandingOrder;
import com.hpb.cbs.service.StandingOrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
public class StandingOrderJob {

    private static final Logger log = LoggerFactory.getLogger(StandingOrderJob.class);

    @Autowired
    private StandingOrderService standingOrderService;

    @Scheduled(cron = "${cbs.standing-orders.cron:0 0 6 * * ?}")
    public void run() {
        LocalDate today = LocalDate.now();
        List<StandingOrder> due = standingOrderService.due(today);
        log.info("Standing orders due {}: {}", today, due.size());
        for (StandingOrder so : due) {
            try {
                standingOrderService.execute(so, today);
            } catch (Exception e) {
                log.error("Standing order " + so.getId() + " crashed", e);
            }
        }
    }
}

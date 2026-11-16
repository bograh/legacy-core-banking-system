package com.hpb.cbs.batch;

import com.hpb.cbs.service.CardSettlementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class CardAuthExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(CardAuthExpiryJob.class);

    @Autowired
    private CardSettlementService cardSettlementService;

    @Scheduled(cron = "${cbs.cards.auth-expiry.cron:0 30 1 * * ?}")
    public void run() {
        try {
            int n = cardSettlementService.expireStaleAuthorisations(new Date());
            log.info("Card authorisation expiry: {} expired", n);
        } catch (Exception e) {
            log.error("Card authorisation expiry failed", e);
        }
    }
}

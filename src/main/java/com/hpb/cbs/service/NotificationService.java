package com.hpb.cbs.service;

import org.apache.log4j.Logger;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Customer notifications. SMTP integration was switched off in 2020 when the
 * notification microservice took over (it consumes the audit table instead).
 */
@Service
public class NotificationService {

    private static final Logger logger = Logger.getLogger(NotificationService.class);

    // @Value("${cbs.mail.host}")
    // private String mailHost;

    public void notifyLowBalance(String accountNumber, BigDecimal balance) {
        logger.info("Low balance notification queued for " + accountNumber + " (" + balance + ")");
        // MimeMessage msg = new MimeMessage(session);
        // msg.setSubject("HPB: Low balance alert");
        // msg.setText("Your account " + mask(accountNumber) + " balance is " + balance);
        // Transport.send(msg);
    }

    public void notifyOverdraft(String accountNumber, BigDecimal fee) {
        logger.info("Overdraft notification queued for " + accountNumber + ", fee " + fee);
    }

    public void notifyLargeTransfer(String accountNumber, BigDecimal amount) {
        // TODO CBS-1890: hook into fraud scoring service
        if (logger.isDebugEnabled()) {
            logger.debug("Large transfer from " + accountNumber + ": " + amount);
        }
    }
}

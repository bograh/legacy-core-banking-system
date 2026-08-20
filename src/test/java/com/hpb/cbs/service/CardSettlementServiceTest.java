package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dao.CardTransactionDao;
import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.dto.CardSettlementRecord;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.CardTransaction;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.Map;

import static org.junit.Assert.assertEquals;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class CardSettlementServiceTest {

    private static final String JDOE_CARD = "4000123412341234";
    private static final String JDOE_ACCOUNT = "1002003002";

    @Autowired
    private CardService cardService;

    @Autowired
    private CardSettlementService settlementService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private CardTransactionDao cardTransactionDao;

    private CardAuthResponse auth(String amount) {
        CardAuthRequest req = new CardAuthRequest();
        req.setCardNumber(JDOE_CARD);
        req.setAmount(new BigDecimal(amount));
        req.setMerchant("BURGER SHACK");
        return cardService.authorize(req);
    }

    private Map<String, Object> settle(String authCode, String amount) {
        return settlementService.settle(Collections.singletonList(
                new CardSettlementRecord(JDOE_CARD, authCode, new BigDecimal(amount), "BURGER SHACK")));
    }

    private Account account() {
        return accountDao.findByAccountNumber(JDOE_ACCOUNT);
    }

    @Test
    public void settlementDebitsAndReleasesHold() {
        CardAuthResponse r = auth("40.00");
        Map<String, Object> result = settle(r.getAuthCode(), "40.00");
        assertEquals(1, result.get("matched"));
        assertEquals(new BigDecimal("1160.50"), account().getBalance());
        assertEquals(new BigDecimal("1160.50"), accountService.getAvailableBalance(account()));
    }

    @Test
    public void settledAmountCanIncludeTip() {
        CardAuthResponse r = auth("40.00");
        settle(r.getAuthCode(), "46.00");
        assertEquals(new BigDecimal("1154.50"), account().getBalance());
        assertEquals(new BigDecimal("1154.50"), accountService.getAvailableBalance(account()));
    }

    @Test
    public void unmatchedRecordIsForcePosted() {
        Map<String, Object> result = settle("999999", "12.30");
        assertEquals(1, result.get("forcePosted"));
        assertEquals(new BigDecimal("1188.20"), account().getBalance());
    }

    @Test
    public void staleAuthorisationExpires() {
        auth("75.00");
        Date inEightDays = new Date(System.currentTimeMillis() + 8L * 24 * 3600 * 1000);
        assertEquals(1, settlementService.expireStaleAuthorisations(inEightDays));
        assertEquals(new BigDecimal("1200.50"), accountService.getAvailableBalance(account()));
        CardTransaction ct = cardTransactionDao.findTop50ByCardIdOrderByCreatedAtDesc(
                cardService.find(JDOE_CARD).getId()).get(0);
        assertEquals(CardTransaction.EXPIRED, ct.getStatus());
        assertEquals("RELEASED", accountHoldDao.findById(ct.getHoldId()).get().getStatus());
    }
}

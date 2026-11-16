package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.CardDao;
import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.Card;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
public class CardServiceTest {

    private static final String JDOE_CARD = "4000123412341234";
    private static final String ASMITH_CARD = "4000901290129012";

    @Autowired
    private CardService cardService;

    @Autowired
    private CardDao cardDao;

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private AccountService accountService;

    private CardAuthResponse auth(String card, String amount) {
        CardAuthRequest req = new CardAuthRequest();
        req.setCardNumber(card);
        req.setAmount(new BigDecimal(amount));
        req.setMerchant("CORNER GROCERY");
        return cardService.authorize(req);
    }

    @Test
    public void newCardIsInactiveWithThreeYearExpiry() {
        Card card = cardService.issue("1002003001");
        assertEquals(Card.STATUS_INACTIVE, card.getStatus());
        assertEquals(16, card.getCardNumber().length());
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.YEAR, 3);
        assertEquals(new SimpleDateFormat("MM/yy").format(cal.getTime()), card.getExpiry());
    }

    @Test
    public void purchaseApprovedAndHeld() {
        CardAuthResponse r = auth(JDOE_CARD, "25.00");
        assertTrue(r.isApproved());
        assertEquals(CardAuthResponse.APPROVED, r.getResponseCode());
        assertNotNull(r.getAuthCode());
        Account account = accountDao.findByAccountNumber("1002003002");
        assertEquals(new BigDecimal("1200.50"), account.getBalance());
        assertEquals(new BigDecimal("1175.50"), accountService.getAvailableBalance(account));
    }

    @Test
    public void atmWithdrawalDebitedImmediately() {
        CardAuthRequest req = new CardAuthRequest();
        req.setCardNumber(JDOE_CARD);
        req.setAmount(new BigDecimal("60.00"));
        req.setMerchant("HPB ATM 0012");
        req.setChannel("ATM");
        assertTrue(cardService.authorize(req).isApproved());
        assertEquals(new BigDecimal("1140.50"), accountDao.findByAccountNumber("1002003002").getBalance());
    }

    @Test
    public void blockedCardDeclined() {
        CardAuthResponse r = auth(ASMITH_CARD, "10.00");
        assertFalse(r.isApproved());
        assertEquals(CardAuthResponse.RESTRICTED_CARD, r.getResponseCode());
    }

    @Test
    public void unknownCardDeclined() {
        assertEquals(CardAuthResponse.INVALID_CARD, auth("4999999999999999", "10.00").getResponseCode());
    }

    @Test
    public void dailyLimitEnforcedAcrossTransactions() {
        assertTrue(auth(JDOE_CARD, "600.00").isApproved());
        CardAuthResponse second = auth(JDOE_CARD, "450.00");
        assertFalse(second.isApproved());
        assertEquals(CardAuthResponse.LIMIT_EXCEEDED, second.getResponseCode());
    }

    @Test
    public void insufficientFundsIncludesOverdraft() {
        cardService.changeDailyLimit(JDOE_CARD, new BigDecimal("5000"));
        assertTrue(auth(JDOE_CARD, "1700.00").isApproved());
        assertEquals(CardAuthResponse.INSUFFICIENT_FUNDS, auth(JDOE_CARD, "1.00").getResponseCode());
    }

    @Test
    public void expiredCardDeclined() {
        Card card = cardDao.findByCardNumber(JDOE_CARD);
        card.setExpiry("01/20");
        cardDao.save(card);
        assertEquals(CardAuthResponse.EXPIRED_CARD, auth(JDOE_CARD, "10.00").getResponseCode());
    }

    @Test
    public void unblockRestoresCard() {
        cardService.unblock(ASMITH_CARD);
        assertTrue(auth(ASMITH_CARD, "10.00").isApproved());
    }
}

package com.hpb.cbs.service;

import com.hpb.cbs.dto.CardAuthRequest;
import com.hpb.cbs.dto.CardAuthResponse;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.exception.BankingException;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
@Transactional
@WithMockUser(username = "jdoe", roles = "CUSTOMER")
public class CardSelfServiceTest {

    private static final String JDOE_CARD = "4000123412341234";
    private static final String ASMITH_CARD = "4000901290129012";

    @Autowired
    private CardService cardService;

    private CardAuthResponse auth(String channel) {
        CardAuthRequest req = new CardAuthRequest();
        req.setCardNumber(JDOE_CARD);
        req.setAmount(new BigDecimal("20.00"));
        req.setMerchant("BOOKSHOP");
        req.setChannel(channel);
        return cardService.authorize(req);
    }

    @Test
    public void frozenCardDeclinedUntilUnfrozen() {
        cardService.freezeByCardholder(JDOE_CARD);
        assertFalse(auth("POS").isApproved());
        cardService.unfreezeByCardholder(JDOE_CARD);
        assertTrue(auth("POS").isApproved());
    }

    @Test(expected = BankingException.class)
    public void bankBlockCannotBeLiftedByCardholder() {
        cardService.unfreezeByCardholder(ASMITH_CARD);
    }

    @Test
    public void lostCardIsReplacedWithSameLimit() {
        Card replacement = cardService.reportLost(JDOE_CARD, "Left on the train");
        Card old = cardService.find(JDOE_CARD);
        assertEquals(Card.STATUS_LOST, old.getStatus());
        assertEquals(replacement.getCardNumber(), old.getReplacedBy());
        assertEquals(Card.STATUS_INACTIVE, replacement.getStatus());
        assertEquals(old.getDailyLimit(), replacement.getDailyLimit());
        assertEquals("1002003002", replacement.getAccount().getAccountNumber());
    }

    @Test
    public void onlinePurchasesCanBeSwitchedOff() {
        cardService.setOnlinePurchases(JDOE_CARD, false);
        assertFalse(auth("ECOM").isApproved());
        assertTrue(auth("POS").isApproved());
    }

    @Test(expected = BankingException.class)
    public void travelNoticeLimitedTo90Days() {
        cardService.setTravelNotice(JDOE_CARD, LocalDate.now(), LocalDate.now().plusDays(120), "Ghana");
    }

    @Test
    public void csvCellsAreQuotedAndFormulaSafe() {
        assertEquals("\"Rent \"\"Nov\"\"\"", StatementExportService.cell("Rent \"Nov\""));
        assertEquals("\"'=HYPERLINK(1)\"", StatementExportService.cell("=HYPERLINK(1)"));
        assertEquals("", StatementExportService.cell(null));
    }
}

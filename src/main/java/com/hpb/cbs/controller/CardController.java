package com.hpb.cbs.controller;

import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.CardTransaction;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.AccountServicingService;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    @Autowired
    private CardService cardService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountServicingService accountServicingService;

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Card> cards = SecurityUtils.isStaff() ? cardService.all()
                : cardService.forUser(SecurityUtils.currentUsername());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Card c : cards) {
            out.add(Views.card(c));
        }
        return out;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> issue(@RequestBody Map<String, String> body) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Cards are issued by branch staff");
        }
        return new ResponseEntity<Map<String, Object>>(Views.card(cardService.issue(body.get("accountNumber"))),
                HttpStatus.CREATED);
    }

    @GetMapping("/{cardNumber}/transactions")
    public List<Map<String, Object>> transactions(@PathVariable String cardNumber) {
        Card card = owned(cardNumber);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (CardTransaction t : cardService.recentTransactions(card)) {
            out.add(Views.cardTxn(t));
        }
        return out;
    }

    @PostMapping("/{cardNumber}/activate")
    public Map<String, Object> activate(@PathVariable String cardNumber) {
        owned(cardNumber);
        return Views.card(cardService.activate(cardNumber));
    }

    @PostMapping("/{cardNumber}/block")
    public Map<String, Object> block(@PathVariable String cardNumber, @RequestParam(required = false) String reason) {
        owned(cardNumber);
        String by = SecurityUtils.isStaff() ? "Bank" : "Customer";
        return Views.card(cardService.block(cardNumber, by + ": " + (reason == null ? "no reason given" : reason)));
    }

    @PostMapping("/{cardNumber}/unblock")
    public Map<String, Object> unblock(@PathVariable String cardNumber) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Please call the card centre to unblock your card");
        }
        return Views.card(cardService.unblock(cardNumber));
    }

    /**
     * Decreases apply at once (200); increases go to the approval queue (202 + approval request).
     */
    @PutMapping("/{cardNumber}/limit")
    public ResponseEntity<Object> limit(@PathVariable String cardNumber, @RequestBody Map<String, String> body) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Limit changes are done by branch staff");
        }
        ApprovalRequest req = accountServicingService.requestCardLimit(cardNumber, new BigDecimal(body.get("dailyLimit")));
        if (req == null) {
            return ResponseEntity.ok(Views.card(cardService.find(cardNumber)));
        }
        return ResponseEntity.accepted().body(req);
    }

    private Card owned(String cardNumber) {
        Card card = cardService.find(cardNumber);
        if (!SecurityUtils.canActFor(card.getAccount().getCustomer())) {
            throw new AccessDeniedException("Not your card");
        }
        return card;
    }
}

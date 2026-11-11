package com.hpb.cbs.controller;

import com.hpb.cbs.entity.Card;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Card self-service for customers (CBS-2494). Cards are addressed by their position in the
 * customer's own list so that card numbers never appear in URLs or forms.
 */
@Controller
public class CardWebController {

    @Autowired
    private CardService cardService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    private List<Card> myCards() {
        if (SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Use the account screen for staff card actions");
        }
        return new ArrayList<Card>(cardService.forUser(SecurityUtils.currentUsername()));
    }

    private Card myCard(int index) {
        List<Card> cards = myCards();
        if (index < 0 || index >= cards.size()) {
            throw new AccessDeniedException("Not your card");
        }
        return cards.get(index);
    }

    @GetMapping("/cards")
    public String cards(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("cards", myCards());
        model.addAttribute("today", LocalDate.now());
        return "banking/cards";
    }

    @PostMapping("/cards/{index}/{action:activate|freeze|unfreeze|online-on|online-off}")
    public String change(@PathVariable int index, @PathVariable String action, RedirectAttributes ra) {
        Card card = myCard(index);
        try {
            switch (action) {
                case "activate": cardService.activate(card.getCardNumber()); break;
                case "freeze": cardService.freezeByCardholder(card.getCardNumber()); break;
                case "unfreeze": cardService.unfreezeByCardholder(card.getCardNumber()); break;
                case "online-on": cardService.setOnlinePurchases(card.getCardNumber(), true); break;
                default: cardService.setOnlinePurchases(card.getCardNumber(), false); break;
            }
            ra.addFlashAttribute("message", "Card " + card.getMaskedNumber() + " updated");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cards";
    }

    @PostMapping("/cards/{index}/lost")
    public String lost(@PathVariable int index, @RequestParam(required = false) String circumstances,
                       RedirectAttributes ra) {
        Card card = myCard(index);
        try {
            Card replacement = cardService.reportLost(card.getCardNumber(), circumstances);
            ra.addFlashAttribute("message", "Card " + card.getMaskedNumber() + " stopped. Replacement "
                    + replacement.getMaskedNumber() + " is on its way; activate it here when it arrives.");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cards";
    }

    @PostMapping("/cards/{index}/travel")
    public String travel(@PathVariable int index,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         @RequestParam(required = false) String note, RedirectAttributes ra) {
        Card card = myCard(index);
        try {
            cardService.setTravelNotice(card.getCardNumber(), from, to, note);
            ra.addFlashAttribute("message", from == null ? "Travel notice removed" : "Travel notice saved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/cards";
    }
}

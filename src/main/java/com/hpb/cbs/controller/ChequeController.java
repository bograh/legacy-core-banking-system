package com.hpb.cbs.controller;

import com.hpb.cbs.entity.ChequeDeposit;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.BusinessCalendar;
import com.hpb.cbs.service.ChequeService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Teller cheque deposits and back-office returns (CBS-2506).
 */
@Controller
public class ChequeController {

    @Autowired
    private ChequeService chequeService;

    @Autowired
    private BusinessCalendar calendar;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @GetMapping("/teller/cheques")
    public String cheques(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("cheques", chequeService.recent());
        model.addAttribute("admin", SecurityUtils.hasRole("ADMIN"));
        return "teller/cheques";
    }

    @PostMapping("/teller/cheques")
    public String deposit(@RequestParam String accountNumber, @RequestParam BigDecimal amount,
                          @RequestParam String drawerBankCode, @RequestParam String drawerAccount,
                          @RequestParam(required = false) String chequeNumber, RedirectAttributes ra) {
        try {
            ChequeDeposit c = chequeService.deposit(accountNumber.trim(), amount, drawerBankCode.trim(), drawerAccount,
                    chequeNumber);
            ra.addFlashAttribute("message", "Cheque " + c.getChequeRef() + " for " + c.getAmount() + " paid into "
                    + accountNumber + ". Funds available on " + c.getClearDate() + ".");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/cheques";
    }

    @PostMapping("/teller/cheques/{chequeRef}/return")
    public String returnCheque(@PathVariable String chequeRef, @RequestParam String reason, RedirectAttributes ra) {
        try {
            chequeService.returnCheque(chequeRef, reason);
            ra.addFlashAttribute("message", "Cheque " + chequeRef + " returned unpaid");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/cheques";
    }

    /** back office: run the morning clearing now (normally ChequeClearingJob at 07:00) */
    @PostMapping("/teller/cheques/clearing")
    public String clearing(RedirectAttributes ra) {
        if (!SecurityUtils.hasRole("ADMIN")) {
            throw new AccessDeniedException("Back office only");
        }
        int n = chequeService.processClearing(calendar.today());
        ra.addFlashAttribute("message", "Clearing run for " + calendar.today() + ": " + n + " cheques updated");
        return "redirect:/teller/cheques";
    }
}

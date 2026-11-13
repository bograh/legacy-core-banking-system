package com.hpb.cbs.controller;

import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.NotificationPreference;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.CustomerAlertService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Customer inbox and alert settings (CBS-2515).
 */
@Controller
public class MessagesWebController {

    @Autowired
    private CustomerAlertService alertService;

    @Autowired
    private AccountService accountService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    private Customer me() {
        Customer c = accountService.findCustomerByUsername(SecurityUtils.currentUsername());
        if (c == null) {
            throw new AccessDeniedException("Online banking pages are for customers");
        }
        return c;
    }

    @GetMapping("/messages")
    public String messages(Model model) {
        Customer c = me();
        model.addAttribute("bankName", bankName);
        model.addAttribute("messages", alertService.inbox(c.getId()));
        model.addAttribute("prefs", alertService.preferences(c.getId()));
        model.addAttribute("customer", c);
        return "banking/messages";
    }

    @PostMapping("/messages/settings")
    public String settings(@RequestParam(defaultValue = "false") boolean emailEnabled,
                           @RequestParam(defaultValue = "false") boolean smsEnabled,
                           @RequestParam(required = false) BigDecimal largeDebitThreshold,
                           @RequestParam(required = false) BigDecimal lowBalanceThreshold,
                           @RequestParam(defaultValue = "false") boolean cardDeclines,
                           @RequestParam(defaultValue = "false") boolean requestOutcomes,
                           RedirectAttributes ra) {
        NotificationPreference p = alertService.preferences(me().getId());
        p.setEmailEnabled(emailEnabled);
        p.setSmsEnabled(smsEnabled);
        p.setLargeDebitThreshold(largeDebitThreshold);
        p.setLowBalanceThreshold(lowBalanceThreshold);
        p.setCardDeclines(cardDeclines);
        p.setRequestOutcomes(requestOutcomes);
        alertService.savePreferences(p);
        ra.addFlashAttribute("message", "Alert settings saved");
        return "redirect:/messages";
    }
}

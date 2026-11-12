package com.hpb.cbs.controller;

import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.exception.AccountNotFoundException;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.AccountServicingService;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.service.DormancyService;
import com.hpb.cbs.service.FeeArrearsService;
import com.hpb.cbs.service.HoldService;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Staff account servicing screen (CBS-2463): status, holds, overdraft and cards for one account.
 *
 * @author rkumar
 * @since 4.9
 */
@Controller
@RequestMapping("/teller/accounts")
public class AccountServicingController {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountServicingService servicingService;

    @Autowired
    private HoldService holdService;

    @Autowired
    private CardService cardService;

    @Autowired
    private FeeArrearsService feeArrearsService;

    @Autowired
    private DormancyService dormancyService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @ModelAttribute
    public void common(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("username", SecurityUtils.currentUsername());
    }

    @GetMapping
    public String lookup(@RequestParam(required = false) String q, RedirectAttributes ra) {
        if (StringUtils.isBlank(q)) {
            return "redirect:/teller";
        }
        try {
            return "redirect:/teller/accounts/" + accountService.findAccount(q.trim()).getAccountNumber();
        } catch (AccountNotFoundException e) {
            ra.addFlashAttribute("error", "No account " + q.trim());
            return "redirect:/teller";
        }
    }

    @GetMapping("/{accountNumber}")
    public String account(@PathVariable String accountNumber, Model model) {
        Account account = accountService.findAccount(accountNumber);
        model.addAttribute("account", accountService.toDTO(account));
        model.addAttribute("customer", account.getCustomer());
        model.addAttribute("holds", holdService.holdsFor(accountNumber));
        model.addAttribute("cards", cardService.forAccount(account));
        model.addAttribute("pending", servicingService.pendingFor(accountNumber));
        model.addAttribute("transactions", accountService.getRecentTransactions(accountNumber));
        model.addAttribute("feeArrears", feeArrearsService.forAccount(account));
        return "teller/account";
    }

    @PostMapping("/{accountNumber}/freeze")
    public String freeze(@PathVariable String accountNumber, @RequestParam String reason, RedirectAttributes ra) {
        try {
            if (StringUtils.isBlank(reason)) {
                throw new BankingException("A reason is required");
            }
            accountService.freezeAccount(accountNumber, reason);
            ra.addFlashAttribute("message", "Account " + accountNumber + " frozen");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/unfreeze")
    public String unfreeze(@PathVariable String accountNumber, @RequestParam String reason, RedirectAttributes ra) {
        try {
            ApprovalRequest a = servicingService.requestUnfreeze(accountNumber, reason);
            ra.addFlashAttribute("message", "Unfreeze sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/close")
    public String close(@PathVariable String accountNumber, @RequestParam String reason, RedirectAttributes ra) {
        try {
            ApprovalRequest a = servicingService.requestClosure(accountNumber, reason);
            ra.addFlashAttribute("message", "Closure sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/overdraft")
    public String overdraft(@PathVariable String accountNumber, @RequestParam BigDecimal limit, RedirectAttributes ra) {
        try {
            ApprovalRequest a = servicingService.requestOverdraftChange(accountNumber, limit);
            ra.addFlashAttribute("message", "Overdraft change sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/holds")
    public String placeHold(@PathVariable String accountNumber, @RequestParam BigDecimal amount,
                            @RequestParam String holdType, @RequestParam String reason,
                            @RequestParam(required = false) String expiryDate, RedirectAttributes ra) {
        try {
            if (StringUtils.isBlank(reason)) {
                throw new BankingException("A reason is required");
            }
            holdService.placeHold(accountNumber, amount, holdType, reason,
                    StringUtils.isBlank(expiryDate) ? null : DateUtil.parse(expiryDate));
            ra.addFlashAttribute("message", "Hold of " + amount + " placed on " + accountNumber);
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/holds/{holdId}/release")
    public String releaseHold(@PathVariable String accountNumber, @PathVariable Long holdId,
                              @RequestParam(required = false) String reason, RedirectAttributes ra) {
        try {
            ApprovalRequest a = servicingService.requestHoldRelease(holdId, reason);
            ra.addFlashAttribute("message", a == null ? "Hold #" + holdId + " released"
                    : "Release of hold #" + holdId + " sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    // ---------------------------------------------------------------- cards (CBS-2474)

    @PostMapping("/{accountNumber}/cards")
    public String issueCard(@PathVariable String accountNumber, RedirectAttributes ra) {
        try {
            Card card = cardService.issue(accountNumber);
            ra.addFlashAttribute("message", "Card " + card.getMaskedNumber() + " issued (inactive until the customer activates it)");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/cards/{cardNumber}/block")
    public String blockCard(@PathVariable String accountNumber, @PathVariable String cardNumber,
                            @RequestParam(required = false) String reason, RedirectAttributes ra) {
        try {
            Card card = cardService.block(ownCard(accountNumber, cardNumber).getCardNumber(),
                    "Bank: " + (StringUtils.isBlank(reason) ? "no reason given" : reason));
            ra.addFlashAttribute("message", "Card " + card.getMaskedNumber() + " blocked");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/cards/{cardNumber}/unblock")
    public String unblockCard(@PathVariable String accountNumber, @PathVariable String cardNumber,
                              RedirectAttributes ra) {
        try {
            Card card = cardService.unblock(ownCard(accountNumber, cardNumber).getCardNumber());
            ra.addFlashAttribute("message", "Card " + card.getMaskedNumber() + " unblocked");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/cards/{cardNumber}/limit")
    public String cardLimit(@PathVariable String accountNumber, @PathVariable String cardNumber,
                            @RequestParam BigDecimal dailyLimit, RedirectAttributes ra) {
        try {
            ApprovalRequest a = servicingService.requestCardLimit(ownCard(accountNumber, cardNumber).getCardNumber(),
                    dailyLimit);
            ra.addFlashAttribute("message", a == null ? "Daily limit changed to " + dailyLimit
                    : "Limit increase sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    private Card ownCard(String accountNumber, String cardNumber) {
        Card card = cardService.find(cardNumber);
        if (!card.getAccount().getAccountNumber().equals(accountNumber)) {
            throw new BankingException("Card does not belong to account " + accountNumber);
        }
        return card;
    }

    private static String back(String accountNumber) {
        return "redirect:/teller/accounts/" + accountNumber;
    }

    // --------------------------------------------- dormancy and fee arrears (CBS-2502)

    @PostMapping("/{accountNumber}/reactivate")
    public String reactivate(@PathVariable String accountNumber, @RequestParam String idChecked, RedirectAttributes ra) {
        try {
            ApprovalRequest a = dormancyService.requestReactivation(accountNumber, idChecked);
            ra.addFlashAttribute("message", "Reactivation sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }

    @PostMapping("/{accountNumber}/arrears/{id}/waive")
    public String waive(@PathVariable String accountNumber, @PathVariable Long id, @RequestParam String reason,
                        RedirectAttributes ra) {
        try {
            if (StringUtils.isBlank(reason)) {
                throw new BankingException("A reason is required");
            }
            feeArrearsService.waive(id, reason);
            ra.addFlashAttribute("message", "Fee waived");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return back(accountNumber);
    }
}

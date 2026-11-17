package com.hpb.cbs.controller;

import com.hpb.cbs.dto.AccountDTO;
import com.hpb.cbs.dto.CustomerDto;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.TellerTill;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.ApprovalService;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.service.KycService;
import com.hpb.cbs.service.LoanService;
import com.hpb.cbs.service.TransactionService;
import com.hpb.cbs.service.ReversalService;
import com.hpb.cbs.service.TermDepositService;
import com.hpb.cbs.service.TillService;
import com.hpb.cbs.service.TransferService;
import com.hpb.cbs.util.MoneyUtil;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Branch teller screens (replaced the Swing teller client, CBS-1402).
 *
 * @author rkumar
 * @since 3.1
 */
@Controller
@RequestMapping("/teller")
public class TellerController {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private TillService tillService;

    @Autowired
    private ReversalService reversalService;

    @Autowired
    private KycService kycService;

    @Autowired
    private CardService cardService;

    @Autowired
    private LoanService loanService;

    @Autowired
    private TermDepositService termDepositService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @ModelAttribute
    public void common(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("username", SecurityUtils.currentUsername());
    }

    @GetMapping
    public String home(Model model) {
        model.addAttribute("pendingApprovals", approvalService.pending().size());
        model.addAttribute("till", tillService.currentTill());
        return "teller/home";
    }

    @PostMapping("/deposit")
    public String deposit(@ModelAttribute TransactionRequest request, RedirectAttributes ra) {
        try {
            AccountTransaction t = transactionService.deposit(request);
            ra.addFlashAttribute("message", "Deposited " + t.getAmount() + " to " + request.getAccountNumber()
                    + " (ref " + t.getReference() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller";
    }

    @PostMapping("/withdraw")
    public String withdraw(@ModelAttribute TransactionRequest request, RedirectAttributes ra) {
        try {
            BigDecimal amount = MoneyUtil.toMoney(request.getAmount());
            if (approvalService.requiresApproval(amount)) {
                ApprovalRequest a = approvalService.submit(ApprovalRequest.TYPE_LARGE_WITHDRAWAL,
                        request.getAccountNumber(), amount, request,
                        "Withdrawal " + amount + " from " + request.getAccountNumber());
                ra.addFlashAttribute("message", "Withdrawal sent for approval (request #" + a.getId() + ")");
            } else {
                AccountTransaction t = transactionService.withdraw(request);
                ra.addFlashAttribute("message", "Withdrew " + t.getAmount() + " from " + request.getAccountNumber()
                        + " (ref " + t.getReference() + ")");
            }
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (Exception e) {
            ra.addFlashAttribute("error", "Transaction could not be completed. Please retry.");
        }
        return "redirect:/teller";
    }

    @PostMapping("/transfer")
    public String transfer(@ModelAttribute TransferRequest request, RedirectAttributes ra) {
        try {
            String ref = transferService.transfer(request);
            ra.addFlashAttribute("message", "Transfer completed (ref " + ref + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller";
    }

    @PostMapping("/reversals")
    public String requestReversal(@RequestParam String reference, @RequestParam String reason, RedirectAttributes ra) {
        try {
            Map<String, Object> prepared = reversalService.prepare(reference, reason);
            ApprovalRequest a = approvalService.submit(ApprovalRequest.TYPE_REVERSAL,
                    (String) prepared.get("accountNumber"), (BigDecimal) prepared.get("amount"),
                    prepared.get("payload"), (String) prepared.get("summary"));
            ra.addFlashAttribute("message", "Reversal of " + reference + " sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller";
    }

    // ---------------------------------------------------------------- till

    @GetMapping("/till")
    public String till(Model model) {
        TellerTill till = tillService.currentTill();
        model.addAttribute("till", till);
        model.addAttribute("movements", tillService.movements(till));
        model.addAttribute("todaysTills", tillService.tillsFor(LocalDate.now()));
        return "teller/till";
    }

    @PostMapping("/till/open")
    public String openTill(@RequestParam String tillCode, @RequestParam BigDecimal openingCash, RedirectAttributes ra) {
        try {
            tillService.open(tillCode, openingCash);
            ra.addFlashAttribute("message", "Till " + tillCode + " opened");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/till";
    }

    @PostMapping("/till/vault")
    public String vault(@RequestParam String direction, @RequestParam BigDecimal amount, RedirectAttributes ra) {
        try {
            tillService.vaultTransfer(direction, amount, null);
            ra.addFlashAttribute("message", "Vault transfer recorded");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/till";
    }

    @PostMapping("/till/close")
    public String closeTill(@RequestParam BigDecimal declaredCash, RedirectAttributes ra) {
        try {
            TellerTill t = tillService.close(declaredCash);
            ra.addFlashAttribute("message", "Till " + t.getTillCode() + " closed. Variance " + t.getVariance());
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/till";
    }

    // ---------------------------------------------------------------- customers

    @GetMapping("/customers")
    public String customers(@RequestParam(required = false) String q, Model model) {
        model.addAttribute("q", q);
        model.addAttribute("customers", accountService.searchCustomers(q));
        return "teller/customers";
    }

    @GetMapping("/customers/new")
    public String newCustomer() {
        return "teller/onboard";
    }

    @PostMapping("/customers")
    public String createCustomer(@ModelAttribute CustomerDto dto,
                                 @RequestParam(required = false) String accountType,
                                 @RequestParam(required = false) BigDecimal initialDeposit,
                                 RedirectAttributes ra) {
        try {
            dto.setKycStatus(KycService.PENDING);
            Customer c = accountService.createCustomer(dto);
            ApprovalRequest a = kycService.submitForVerification(c.getId(), accountType, initialDeposit);
            ra.addFlashAttribute("message", "Customer " + c.getCustomerNumber() + " created. KYC verification sent"
                    + " for approval (request #" + a.getId() + ")"
                    + (StringUtils.isNotBlank(accountType) ? "; the account is opened once approved" : ""));
            return "redirect:/teller/customers/" + c.getId();
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/teller/customers/new";
        }
    }

    @GetMapping("/customers/{id}")
    public String customer(@PathVariable Long id, Model model) {
        Customer c = accountService.getCustomer(id);
        List<AccountDTO> accounts = new ArrayList<AccountDTO>();
        List<Card> cards = new ArrayList<Card>();
        for (Account a : c.getAccounts()) {
            accounts.add(accountService.toDTO(a));
            cards.addAll(cardService.forAccount(a));
        }
        model.addAttribute("customer", c);
        model.addAttribute("accounts", accounts);
        model.addAttribute("cards", cards);
        model.addAttribute("loans", loanService.loansForCustomer(id));
        model.addAttribute("termDeposits", termDepositService.forCustomer(id));
        model.addAttribute("kycRequest", kycService.pendingRequest(id));
        return "teller/customer";
    }

    @PostMapping("/customers/{id}/kyc")
    public String submitKyc(@PathVariable Long id, RedirectAttributes ra) {
        try {
            ApprovalRequest a = kycService.submitForVerification(id, null, null);
            ra.addFlashAttribute("message", "KYC verification sent for approval (request #" + a.getId() + ")");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/customers/" + id;
    }

    @PostMapping("/customers/{id}/accounts")
    public String openAccount(@PathVariable Long id, @RequestParam String accountType,
                              @RequestParam(required = false) BigDecimal initialDeposit,
                              @RequestParam(required = false) BigDecimal overdraftLimit, RedirectAttributes ra) {
        try {
            OpenAccountRequest oar = new OpenAccountRequest();
            oar.setCustomerId(id);
            oar.setAccountType(accountType);
            oar.setInitialDeposit(initialDeposit);
            oar.setOverdraftLimit(overdraftLimit);
            Account a = accountService.openAccount(oar);
            ra.addFlashAttribute("message", "Account " + a.getAccountNumber() + " opened");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/customers/" + id;
    }

    // ---------------------------------------------------------------- approvals

    @GetMapping("/approvals")
    public String approvals(Model model) {
        model.addAttribute("pending", approvalService.pending());
        model.addAttribute("recent", approvalService.recent());
        return "teller/approvals";
    }

    @PostMapping("/approvals/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam(required = false) String comment, RedirectAttributes ra) {
        try {
            approvalService.approve(id, comment);
            ra.addFlashAttribute("message", "Request #" + id + " approved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/approvals";
    }

    @PostMapping("/approvals/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String comment, RedirectAttributes ra) {
        try {
            approvalService.reject(id, comment);
            ra.addFlashAttribute("message", "Request #" + id + " rejected");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/teller/approvals";
    }
}

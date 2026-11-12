package com.hpb.cbs.controller;

import com.hpb.cbs.dto.LoanApplicationRequest;
import com.hpb.cbs.dto.TermDepositRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanProduct;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.ApprovalService;
import com.hpb.cbs.service.DepositServicingService;
import com.hpb.cbs.service.LoanPayoffService;
import com.hpb.cbs.service.LoanService;
import com.hpb.cbs.service.TermDepositService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loans and term deposits for customers, and the teller loan screens (CBS-2497).
 *
 * @author mthompson
 * @since 4.10
 */
@Controller
public class LendingWebController {

    @Autowired
    private LoanService loanService;

    @Autowired
    private LoanPayoffService payoffService;

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private DepositServicingService depositServicingService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ApprovalService approvalService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @ModelAttribute
    public void common(Model model) {
        model.addAttribute("bankName", bankName);
    }

    private Loan visibleLoan(String loanNumber) {
        Loan loan = loanService.findLoan(loanNumber);
        if (!SecurityUtils.canActFor(loan.getCustomer())) {
            throw new AccessDeniedException("Not your loan");
        }
        return loan;
    }

    private TermDeposit visibleDeposit(String depositNumber) {
        TermDeposit td = termDepositService.find(depositNumber);
        if (!SecurityUtils.canActFor(td.getCustomer())) {
            throw new AccessDeniedException("Not your deposit");
        }
        return td;
    }

    private List<Account> myActiveAccounts() {
        List<Account> out = new ArrayList<Account>();
        for (Account a : accountService.getAccountsForUser(SecurityUtils.currentUsername())) {
            if (a.isActive()) {
                out.add(a);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ customer loans

    @GetMapping("/loans")
    public String loans(Model model) {
        model.addAttribute("loans", loanService.loansForUser(SecurityUtils.currentUsername()));
        model.addAttribute("products", loanService.products());
        model.addAttribute("accounts", myActiveAccounts());
        return "banking/loans";
    }

    @PostMapping(value = "/loans/apply", params = "preview")
    public String previewApplication(LoanApplicationRequest req, Model model) {
        loans(model);
        model.addAttribute("application", req);
        try {
            LoanProduct product = product(req.getProductCode());
            if (req.getAmount() == null || req.getTermMonths() <= 0) {
                throw new BankingException("Enter an amount and a term");
            }
            model.addAttribute("preview", LoanPayoffService.preview(req.getAmount(), product.getAnnualRate(), req.getTermMonths()));
        } catch (BankingException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "banking/loans";
    }

    @PostMapping("/loans/apply")
    public String apply(LoanApplicationRequest req, RedirectAttributes ra) {
        try {
            Account account = accountService.findAccount(req.getAccountNumber());
            if (!accountService.canAccess(account)) {
                throw new AccessDeniedException("Not your account");
            }
            Loan loan = loanService.apply(req);
            approvalService.submit(ApprovalRequest.TYPE_LOAN, account.getAccountNumber(), loan.getPrincipal(),
                    Collections.singletonMap("loanNumber", loan.getLoanNumber()),
                    "Loan " + loan.getLoanNumber() + " " + loan.getProduct().getCode() + " " + loan.getPrincipal());
            ra.addFlashAttribute("message", "Application " + loan.getLoanNumber() + " received. We will pay the loan into "
                    + account.getAccountNumber() + " once it is approved.");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/loans";
    }

    private LoanProduct product(String code) {
        for (LoanProduct p : loanService.products()) {
            if (p.getCode().equals(code)) {
                return p;
            }
        }
        throw new BankingException("Unknown loan product: " + code);
    }

    @GetMapping({"/loans/{loanNumber}", "/teller/loans/{loanNumber}"})
    public String loan(@PathVariable String loanNumber,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate payoffDate,
                       Model model) {
        Loan loan = visibleLoan(loanNumber);
        model.addAttribute("loan", loan);
        model.addAttribute("schedule", loanService.schedule(loan));
        model.addAttribute("staff", SecurityUtils.isStaff());
        model.addAttribute("accounts", SecurityUtils.isStaff()
                ? accountService.getAccountsForUser(loan.getCustomer().getUsername()) : myActiveAccounts());
        if (Loan.STATUS_ACTIVE.equals(loan.getStatus())) {
            try {
                model.addAttribute("quote", payoffService.quote(loan, payoffDate == null ? LocalDate.now() : payoffDate));
            } catch (BankingException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        return "banking/loan";
    }

    @PostMapping({"/loans/{loanNumber}/repay", "/teller/loans/{loanNumber}/repay"})
    public String repay(@PathVariable String loanNumber, @RequestParam BigDecimal amount,
                        @RequestParam(required = false) String fromAccount, RedirectAttributes ra) {
        Loan loan = visibleLoan(loanNumber);
        try {
            checkAccount(fromAccount);
            loanService.repay(loanNumber, amount, fromAccount);
            ra.addFlashAttribute("message", "Repayment of " + amount + " received");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + base() + "/loans/" + loan.getLoanNumber();
    }

    @PostMapping({"/loans/{loanNumber}/payoff", "/teller/loans/{loanNumber}/payoff"})
    public String payoff(@PathVariable String loanNumber, @RequestParam(required = false) String fromAccount,
                         RedirectAttributes ra) {
        Loan loan = visibleLoan(loanNumber);
        try {
            checkAccount(fromAccount);
            Map<String, Object> q = payoffService.payOff(loanNumber, fromAccount);
            ra.addFlashAttribute("message", "Loan " + loanNumber + " paid off: " + q.get("total") + " taken");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + base() + "/loans/" + loan.getLoanNumber();
    }

    private void checkAccount(String accountNumber) {
        if (accountNumber != null && !accountService.canAccess(accountService.findAccount(accountNumber))) {
            throw new AccessDeniedException("Not your account");
        }
    }

    private static String base() {
        return SecurityUtils.isStaff() ? "/teller" : "";
    }

    // ------------------------------------------------------------- teller loans

    @GetMapping("/teller/loans")
    public String tellerLoans(@RequestParam(required = false, defaultValue = "APPLIED") String status, Model model) {
        List<Loan> list = new ArrayList<Loan>();
        for (Loan l : loanService.allLoans()) {
            if ("ALL".equals(status) || status.equals(l.getStatus())) {
                list.add(l);
            }
        }
        Collections.sort(list, (a, b) -> b.getAppliedDate().compareTo(a.getAppliedDate()));
        model.addAttribute("total", list.size());
        model.addAttribute("loans", list.size() > 200 ? list.subList(0, 200) : list);
        model.addAttribute("status", status);
        model.addAttribute("username", SecurityUtils.currentUsername());
        return "teller/loans";
    }

    // ------------------------------------------------------------ term deposits

    @GetMapping("/deposits")
    public String deposits(Model model) {
        List<Map<String, Object>> rows = new ArrayList<Map<String, Object>>();
        for (TermDeposit td : termDepositService.forUser(SecurityUtils.currentUsername())) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("td", td);
            if (TermDeposit.STATUS_ACTIVE.equals(td.getStatus())) {
                row.put("quote", termDepositService.breakQuote(td));
                row.put("pendingBreak", depositServicingService.pendingBreak(td.getDepositNumber()));
            }
            rows.add(row);
        }
        model.addAttribute("deposits", rows);
        model.addAttribute("accounts", myActiveAccounts());
        model.addAttribute("rates", TermDepositService.RATE_CARD);
        return "banking/deposits";
    }

    @PostMapping("/deposits")
    public String openDeposit(TermDepositRequest req, RedirectAttributes ra) {
        try {
            checkAccount(req.getAccountNumber());
            TermDeposit td = termDepositService.open(req);
            ra.addFlashAttribute("message", "Term deposit " + td.getDepositNumber() + " opened at " + td.getAnnualRate()
                    + ", maturing " + td.getMaturityDate());
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/deposits";
    }

    @PostMapping({"/deposits/{depositNumber}/break", "/teller/deposits/{depositNumber}/break"})
    public String requestBreak(@PathVariable String depositNumber, RedirectAttributes ra) {
        TermDeposit td = visibleDeposit(depositNumber);
        try {
            depositServicingService.requestBreak(depositNumber);
            ra.addFlashAttribute("message", "Early break of " + depositNumber + " requested. The bank will confirm before paying out.");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return SecurityUtils.isStaff() ? "redirect:/teller/customers/" + td.getCustomer().getId() : "redirect:/deposits";
    }

    @PostMapping("/deposits/{depositNumber}/instruction")
    public String instruction(@PathVariable String depositNumber, @RequestParam String atMaturity,
                              @RequestParam(required = false) String payoutAccount, RedirectAttributes ra) {
        visibleDeposit(depositNumber);
        try {
            checkAccount(payoutAccount);
            termDepositService.setMaturityInstruction(depositNumber, "RENEW".equals(atMaturity), payoutAccount);
            ra.addFlashAttribute("message", "Maturity instruction for " + depositNumber + " saved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/deposits";
    }
}

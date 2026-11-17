package com.hpb.cbs.controller;

import com.hpb.cbs.dto.AccountDTO;
import com.hpb.cbs.dto.StatementDTO;
import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.Card;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.service.CardService;
import com.hpb.cbs.service.LoanService;
import com.hpb.cbs.service.TermDepositService;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.AuditService;
import com.hpb.cbs.service.InterestService;
import com.hpb.cbs.service.StatementService;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * JSP back-office / customer pages.
 */
@Controller
public class WebController {

    private static final int DASHBOARD_PAGE_SIZE = 50;

    @Autowired
    private AccountService accountService;

    @Autowired
    private StatementService statementService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private InterestService interestService;

    @Autowired
    private LoanService loanService;

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private CardService cardService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(value = "page", defaultValue = "0") int page, Model model) {
        List<AccountDTO> accounts;
        if (SecurityUtils.isStaff()) {
            Page<AccountDTO> result = accountService.getAccountsPage(Math.max(page, 0), DASHBOARD_PAGE_SIZE);
            if (result.getNumber() >= result.getTotalPages() && result.getTotalPages() > 0) {
                result = accountService.getAccountsPage(result.getTotalPages() - 1, DASHBOARD_PAGE_SIZE);
            }
            accounts = result.getContent();
            model.addAttribute("page", result.getNumber());
            model.addAttribute("totalPages", result.getTotalPages());
            model.addAttribute("totalAccounts", result.getTotalElements());
            model.addAttribute("firstRow", result.getNumber() * DASHBOARD_PAGE_SIZE + 1);
            model.addAttribute("lastRow", result.getNumber() * DASHBOARD_PAGE_SIZE + accounts.size());
        } else {
            accounts = accountService.getAccountDTOsForUser(SecurityUtils.currentUsername());
        }
        model.addAttribute("accounts", accounts);
        model.addAttribute("username", SecurityUtils.currentUsername());
        model.addAttribute("staff", SecurityUtils.isStaff());
        model.addAttribute("bankName", bankName);
        if (!SecurityUtils.isStaff()) {
            String user = SecurityUtils.currentUsername();
            List<Map<String, Object>> loans = new ArrayList<Map<String, Object>>();
            for (Loan l : loanService.loansForUser(user)) {
                loans.add(Views.loan(l));
            }
            List<Map<String, Object>> tds = new ArrayList<Map<String, Object>>();
            for (TermDeposit td : termDepositService.forUser(user)) {
                tds.add(Views.termDeposit(td));
            }
            List<Map<String, Object>> cards = new ArrayList<Map<String, Object>>();
            for (Card c : cardService.forUser(user)) {
                cards.add(Views.card(c));
            }
            model.addAttribute("loans", loans);
            model.addAttribute("termDeposits", tds);
            model.addAttribute("cards", cards);
        }
        return "dashboard";
    }

    @GetMapping("/accounts/{accountNumber}")
    public String account(@PathVariable String accountNumber, Model model) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        model.addAttribute("account", accountService.toDTO(account));
        model.addAttribute("transactions", accountService.getRecentTransactions(accountNumber));
        model.addAttribute("bankName", bankName);
        return "account";
    }

    @GetMapping("/accounts/{accountNumber}/statement")
    public String statement(@PathVariable String accountNumber,
                            @RequestParam(required = false) String from,
                            @RequestParam(required = false) String to,
                            Model model) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        Date fromDate = StringUtils.isBlank(from) ? null : DateUtil.parse(from);
        Date toDate = StringUtils.isBlank(to) ? null : DateUtil.parse(to);
        StatementDTO stmt = statementService.generateStatement(accountNumber, fromDate, toDate);
        model.addAttribute("stmt", stmt);
        model.addAttribute("bankName", bankName);
        return "statement";
    }

    @GetMapping("/admin/audit")
    public String audit(Model model) {
        model.addAttribute("entries", auditService.recent());
        model.addAttribute("runs", interestService.recentRuns());
        model.addAttribute("bankName", bankName);
        return "admin/audit";
    }
}

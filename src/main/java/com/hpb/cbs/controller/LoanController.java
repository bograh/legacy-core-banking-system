package com.hpb.cbs.controller;

import com.hpb.cbs.dto.LoanApplicationRequest;
import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.Loan;
import com.hpb.cbs.entity.LoanProduct;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.ApprovalService;
import com.hpb.cbs.service.LoanPayoffService;
import com.hpb.cbs.service.LoanService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    @Autowired
    private LoanService loanService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private LoanPayoffService loanPayoffService;

    @GetMapping("/products")
    public List<LoanProduct> products() {
        return loanService.products();
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Loan> loans = SecurityUtils.isStaff() ? loanService.allLoans()
                : loanService.loansForUser(SecurityUtils.currentUsername());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Loan l : loans) {
            out.add(Views.loan(l));
        }
        return out;
    }

    @GetMapping("/{loanNumber}")
    public Map<String, Object> get(@PathVariable String loanNumber) {
        Loan loan = loanService.findLoan(loanNumber);
        if (!SecurityUtils.canActFor(loan.getCustomer())) {
            throw new AccessDeniedException("Not your loan");
        }
        Map<String, Object> m = Views.loan(loan);
        m.put("schedule", Views.schedule(loanService.schedule(loan)));
        return m;
    }

    /**
     * Customers apply against their own account; the application goes to the approval queue.
     */
    @PostMapping("/apply")
    public ResponseEntity<Map<String, Object>> apply(@RequestBody LoanApplicationRequest request) {
        Account account = accountService.findAccount(request.getAccountNumber());
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        Loan loan = loanService.apply(request);
        ApprovalRequest approval = approvalService.submit(ApprovalRequest.TYPE_LOAN, account.getAccountNumber(),
                loan.getPrincipal(), Collections.singletonMap("loanNumber", loan.getLoanNumber()),
                "Loan " + loan.getLoanNumber() + " " + loan.getProduct().getCode() + " " + loan.getPrincipal());
        Map<String, Object> body = Views.loan(loan);
        body.put("approvalId", approval.getId());
        return new ResponseEntity<Map<String, Object>>(body, HttpStatus.ACCEPTED);
    }

    @PostMapping("/{loanNumber}/repay")
    public Map<String, Object> repay(@PathVariable String loanNumber, @RequestBody Map<String, String> body) {
        Loan loan = loanService.findLoan(loanNumber);
        if (!SecurityUtils.canActFor(loan.getCustomer())) {
            throw new AccessDeniedException("Not your loan");
        }
        String from = body.get("fromAccount");
        if (from != null && !accountService.canAccess(accountService.findAccount(from))) {
            throw new AccessDeniedException("Not your account");
        }
        loan = loanService.repay(loanNumber, new BigDecimal(body.get("amount")), from);
        return Views.loan(loan);
    }

    /** GET /api/loans/{loanNumber}/payoff-quote?date=2026-12-01 (default today) - CBS-2497 */
    @GetMapping("/{loanNumber}/payoff-quote")
    public Map<String, Object> payoffQuote(@PathVariable String loanNumber,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Loan loan = loanService.findLoan(loanNumber);
        if (!SecurityUtils.canActFor(loan.getCustomer())) {
            throw new AccessDeniedException("Not your loan");
        }
        return loanPayoffService.quote(loan, date == null ? LocalDate.now() : date);
    }

    /** body: optional fromAccount. Pays the loan off today at the quoted amount. */
    @PostMapping("/{loanNumber}/payoff")
    public Map<String, Object> payoff(@PathVariable String loanNumber, @RequestBody(required = false) Map<String, String> body) {
        Loan loan = loanService.findLoan(loanNumber);
        if (!SecurityUtils.canActFor(loan.getCustomer())) {
            throw new AccessDeniedException("Not your loan");
        }
        String from = body == null ? null : body.get("fromAccount");
        if (from != null && !accountService.canAccess(accountService.findAccount(from))) {
            throw new AccessDeniedException("Not your account");
        }
        return loanPayoffService.payOff(loanNumber, from);
    }
}

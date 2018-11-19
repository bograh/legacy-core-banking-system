package com.hpb.cbs.controller;

import com.hpb.cbs.dto.StatementDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.StatementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;

@RestController
public class StatementController {

    @Autowired
    private StatementService statementService;

    @Autowired
    private AccountService accountService;

    /**
     * GET /api/accounts/{accountNumber}/statement?from=2019-01-01&to=2019-01-31
     */
    @GetMapping("/api/accounts/{accountNumber}/statement")
    public StatementDTO statement(@PathVariable String accountNumber,
                                  @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date from,
                                  @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") Date to) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        return statementService.generateStatement(accountNumber, from, to);
    }
}

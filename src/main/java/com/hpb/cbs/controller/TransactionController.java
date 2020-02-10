package com.hpb.cbs.controller;

import com.hpb.cbs.dto.TransactionDTO;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.TransactionService;
import com.hpb.cbs.service.TransferService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountService accountService;

    @PostMapping("/deposit")
    public TransactionDTO deposit(@Valid @RequestBody TransactionRequest request) {
        AccountTransaction t = transactionService.deposit(request);
        return TransactionDTO.from(t);
    }

    @PostMapping("/withdraw")
    public TransactionDTO withdraw(@Valid @RequestBody TransactionRequest request) {
        AccountTransaction t = transactionService.withdraw(request);
        return TransactionDTO.from(t);
    }

    @PostMapping("/transfer")
    public ResponseEntity<Map<String, Object>> transfer(@Valid @RequestBody TransferRequest request) {
        Account from = accountService.findAccount(request.getFromAccount());
        if (!accountService.canAccess(from)) {
            throw new AccessDeniedException("You can only transfer from your own accounts");
        }
        String ref = transferService.transfer(request);
        Map<String, Object> body = new HashMap<String, Object>();
        body.put("reference", ref);
        body.put("status", "COMPLETED");
        body.put("amount", request.getAmount());
        return ResponseEntity.ok(body);
    }
}

package com.hpb.cbs.controller;

import com.hpb.cbs.dto.TransactionDTO;
import com.hpb.cbs.dto.TransactionRequest;
import com.hpb.cbs.dto.TransferRequest;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.service.ApprovalService;
import com.hpb.cbs.util.MoneyUtil;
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

    @Autowired
    private ApprovalService approvalService;

    @PostMapping("/deposit")
    public TransactionDTO deposit(@Valid @RequestBody TransactionRequest request) {
        AccountTransaction t = transactionService.deposit(request);
        return TransactionDTO.from(t);
    }

    /**
     * Withdrawals at or above the approval threshold are queued for a second member of staff.
     */
    @PostMapping("/withdraw")
    public ResponseEntity<?> withdraw(@Valid @RequestBody TransactionRequest request) {
        if (approvalService.requiresApproval(MoneyUtil.toMoney(request.getAmount()))) {
            ApprovalRequest approval = approvalService.submit(ApprovalRequest.TYPE_LARGE_WITHDRAWAL,
                    request.getAccountNumber(), MoneyUtil.toMoney(request.getAmount()), request,
                    "Withdrawal " + request.getAmount() + " from " + request.getAccountNumber());
            Map<String, Object> body = new HashMap<String, Object>();
            body.put("status", "PENDING_APPROVAL");
            body.put("approvalId", approval.getId());
            return ResponseEntity.accepted().body(body);
        }
        AccountTransaction t = transactionService.withdraw(request);
        return ResponseEntity.ok(TransactionDTO.from(t));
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

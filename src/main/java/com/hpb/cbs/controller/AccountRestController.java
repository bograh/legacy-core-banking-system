package com.hpb.cbs.controller;

import com.hpb.cbs.dto.AccountDTO;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.dto.TransactionDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.service.AccountServicingService;
import com.hpb.cbs.service.ApprovalService;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.TransactionService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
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

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountRestController {

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private ApprovalService approvalService;

    @Autowired
    private AccountServicingService accountServicingService;

    @GetMapping
    public List<AccountDTO> list() {
        if (SecurityUtils.isStaff()) {
            return accountService.getAllAccounts();
        }
        return accountService.getAccountDTOsForUser(SecurityUtils.currentUsername());
    }

    @GetMapping("/{accountNumber}")
    public AccountDTO get(@PathVariable String accountNumber) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        return accountService.toDTO(account);
    }

    @GetMapping("/{accountNumber}/transactions")
    public List<TransactionDTO> transactions(@PathVariable String accountNumber,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "50") int size) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        return transactionService.getHistory(accountNumber, page, size);
    }

    @PostMapping
    public ResponseEntity<AccountDTO> open(@RequestBody OpenAccountRequest request) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Only branch staff can open accounts");
        }
        Account account = accountService.openAccount(request);
        return new ResponseEntity<AccountDTO>(accountService.toDTO(account), HttpStatus.CREATED);
    }

    /**
     * Overdraft limit changes always need a second approver.
     */
    @PostMapping("/{accountNumber}/overdraft")
    public ResponseEntity<ApprovalRequest> requestOverdraftChange(@PathVariable String accountNumber,
                                                                  @RequestBody java.util.Map<String, String> body) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Only branch staff can change overdraft limits");
        }
        Account account = accountService.findAccount(accountNumber);
        java.util.Map<String, Object> payload = new java.util.HashMap<String, Object>();
        payload.put("accountNumber", accountNumber);
        payload.put("limit", body.get("limit"));
        ApprovalRequest req = approvalService.submit(ApprovalRequest.TYPE_OVERDRAFT_CHANGE, accountNumber,
                new java.math.BigDecimal(body.get("limit")), payload,
                "Overdraft " + account.getOverdraftLimit() + " -> " + body.get("limit") + " on " + accountNumber);
        return ResponseEntity.accepted().body(req);
    }

    @PostMapping("/{accountNumber}/freeze")
    public ResponseEntity<Void> freeze(@PathVariable String accountNumber,
                                       @RequestParam(required = false) String reason) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Only branch staff can freeze accounts");
        }
        accountService.freezeAccount(accountNumber, reason);
        return ResponseEntity.noContent().build();
    }

    /**
     * Unfreezing and closing go through maker-checker (CBS-2463).
     */
    @PostMapping("/{accountNumber}/unfreeze")
    public ResponseEntity<ApprovalRequest> requestUnfreeze(@PathVariable String accountNumber,
                                                           @RequestParam String reason) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Only branch staff can unfreeze accounts");
        }
        return ResponseEntity.accepted().body(accountServicingService.requestUnfreeze(accountNumber, reason));
    }

    @PostMapping("/{accountNumber}/close")
    public ResponseEntity<ApprovalRequest> requestClosure(@PathVariable String accountNumber,
                                                          @RequestParam String reason) {
        if (!SecurityUtils.isStaff()) {
            throw new AccessDeniedException("Only branch staff can close accounts");
        }
        return ResponseEntity.accepted().body(accountServicingService.requestClosure(accountNumber, reason));
    }
}

package com.hpb.cbs.controller;

import com.hpb.cbs.dto.TermDepositRequest;
import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.entity.TermDeposit;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.DepositServicingService;
import com.hpb.cbs.service.TermDepositService;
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
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/term-deposits")
public class TermDepositController {

    @Autowired
    private TermDepositService termDepositService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private DepositServicingService depositServicingService;

    @GetMapping("/rates")
    public Map<Integer, BigDecimal> rates() {
        return TermDepositService.RATE_CARD;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<TermDeposit> tds = SecurityUtils.isStaff() ? termDepositService.all()
                : termDepositService.forUser(SecurityUtils.currentUsername());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (TermDeposit td : tds) {
            out.add(Views.termDeposit(td));
        }
        return out;
    }

    @GetMapping("/{depositNumber}")
    public Map<String, Object> get(@PathVariable String depositNumber) {
        TermDeposit td = termDepositService.find(depositNumber);
        if (!SecurityUtils.canActFor(td.getCustomer())) {
            throw new AccessDeniedException("Not your deposit");
        }
        return Views.termDeposit(td);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> open(@RequestBody TermDepositRequest request) {
        if (!accountService.canAccess(accountService.findAccount(request.getAccountNumber()))) {
            throw new AccessDeniedException("Not your account");
        }
        return new ResponseEntity<Map<String, Object>>(Views.termDeposit(termDepositService.open(request)),
                HttpStatus.CREATED);
    }

    /**
     * Since 4.10 an early break is a request for approval (CBS-2497); 202 with the request.
     */
    @PostMapping("/{depositNumber}/break")
    public ResponseEntity<Map<String, Object>> breakDeposit(@PathVariable String depositNumber) {
        TermDeposit td = termDepositService.find(depositNumber);
        if (!SecurityUtils.canActFor(td.getCustomer())) {
            throw new AccessDeniedException("Not your deposit");
        }
        ApprovalRequest req = depositServicingService.requestBreak(depositNumber);
        Map<String, Object> body = Views.termDeposit(td);
        body.put("approvalId", req.getId());
        body.put("approvalStatus", req.getStatus());
        return new ResponseEntity<Map<String, Object>>(body, HttpStatus.ACCEPTED);
    }
}

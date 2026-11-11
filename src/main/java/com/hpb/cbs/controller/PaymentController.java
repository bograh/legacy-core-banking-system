package com.hpb.cbs.controller;

import com.hpb.cbs.dto.BeneficiaryRequest;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.dto.StandingOrderRequest;
import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.Beneficiary;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.ExternalPayment;
import com.hpb.cbs.entity.StandingOrder;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.PaymentService;
import com.hpb.cbs.service.StandingOrderService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Beneficiaries, external payments and standing orders.
 */
@RestController
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private StandingOrderService standingOrderService;

    @Autowired
    private AccountService accountService;

    // ------------------------------------------------------------ beneficiaries

    @GetMapping("/api/beneficiaries")
    public List<Map<String, Object>> beneficiaries() {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Beneficiary b : paymentService.beneficiariesFor(SecurityUtils.currentUsername())) {
            out.add(Views.beneficiary(b));
        }
        return out;
    }

    @PostMapping("/api/beneficiaries")
    public ResponseEntity<Map<String, Object>> addBeneficiary(@RequestBody BeneficiaryRequest request,
                                                              @RequestParam(required = false) Long customerId) {
        Customer customer;
        if (SecurityUtils.isStaff() && customerId != null) {
            customer = accountService.getCustomer(customerId);
        } else {
            customer = accountService.findCustomerByUsername(SecurityUtils.currentUsername());
        }
        if (customer == null) {
            throw new BankingException("No customer profile for this login");
        }
        return new ResponseEntity<Map<String, Object>>(Views.beneficiary(paymentService.addBeneficiary(customer, request)),
                HttpStatus.CREATED);
    }

    @PutMapping("/api/beneficiaries/{id}")
    public Map<String, Object> updateBeneficiary(@PathVariable Long id, @RequestBody BeneficiaryRequest request) {
        Beneficiary b = paymentService.findBeneficiary(id);
        if (!SecurityUtils.canActFor(b.getCustomer())) {
            throw new AccessDeniedException("Not your beneficiary");
        }
        return Views.beneficiary(paymentService.updateBeneficiary(b, request));
    }

    @DeleteMapping("/api/beneficiaries/{id}")
    public ResponseEntity<Void> deleteBeneficiary(@PathVariable Long id) {
        Beneficiary b = paymentService.findBeneficiary(id);
        if (!SecurityUtils.canActFor(b.getCustomer())) {
            throw new AccessDeniedException("Not your beneficiary");
        }
        paymentService.deleteBeneficiary(b);
        return ResponseEntity.noContent().build();
    }

    // ---------------------------------------------------------------- payments

    @PostMapping("/api/payments/external")
    public ResponseEntity<Map<String, Object>> sendExternal(@RequestBody ExternalPaymentRequest request) {
        Account from = accountService.findAccount(request.getFromAccount());
        if (!accountService.canAccess(from)) {
            throw new AccessDeniedException("You can only pay from your own accounts");
        }
        ExternalPayment p = paymentService.sendExternal(request, SecurityUtils.currentUsername());
        return new ResponseEntity<Map<String, Object>>(Views.payment(p), HttpStatus.ACCEPTED);
    }

    @GetMapping("/api/payments")
    public List<Map<String, Object>> payments() {
        List<ExternalPayment> list = SecurityUtils.isStaff() ? paymentService.recentPayments()
                : paymentService.paymentsFor(SecurityUtils.currentUsername());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (ExternalPayment p : list) {
            out.add(Views.payment(p));
        }
        return out;
    }

    @GetMapping("/api/payments/{paymentRef}")
    public Map<String, Object> payment(@PathVariable String paymentRef) {
        ExternalPayment p = paymentService.findPayment(paymentRef);
        if (!accountService.canAccess(p.getFromAccount())) {
            throw new AccessDeniedException("Not your payment");
        }
        return Views.payment(p);
    }

    // --------------------------------------------------------- standing orders

    @GetMapping("/api/standing-orders")
    public List<Map<String, Object>> standingOrders() {
        List<StandingOrder> list = SecurityUtils.isStaff() ? standingOrderService.all()
                : standingOrderService.forUser(SecurityUtils.currentUsername());
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (StandingOrder so : list) {
            out.add(Views.standingOrder(so));
        }
        return out;
    }

    @PostMapping("/api/standing-orders")
    public ResponseEntity<Map<String, Object>> createStandingOrder(@RequestBody StandingOrderRequest request) {
        if (!accountService.canAccess(accountService.findAccount(request.getFromAccount()))) {
            throw new AccessDeniedException("Not your account");
        }
        return new ResponseEntity<Map<String, Object>>(Views.standingOrder(standingOrderService.create(request)),
                HttpStatus.CREATED);
    }

    @DeleteMapping("/api/standing-orders/{id}")
    public Map<String, Object> cancelStandingOrder(@PathVariable Long id) {
        StandingOrder so = standingOrderService.find(id);
        if (!accountService.canAccess(so.getFromAccount())) {
            throw new AccessDeniedException("Not your standing order");
        }
        return Views.standingOrder(standingOrderService.cancel(so));
    }

    @PostMapping("/api/standing-orders/{id}/pause")
    public Map<String, Object> pauseStandingOrder(@PathVariable Long id) {
        return Views.standingOrder(standingOrderService.pause(ownStandingOrder(id)));
    }

    @PostMapping("/api/standing-orders/{id}/resume")
    public Map<String, Object> resumeStandingOrder(@PathVariable Long id) {
        return Views.standingOrder(standingOrderService.resume(ownStandingOrder(id)));
    }

    /** body: any of amount, dayOfMonth, endDate ("" clears it) */
    @PutMapping("/api/standing-orders/{id}")
    public Map<String, Object> amendStandingOrder(@PathVariable Long id, @RequestBody Map<String, String> body) {
        StandingOrder so = ownStandingOrder(id);
        BigDecimal amount = body.get("amount") == null ? null : new BigDecimal(body.get("amount"));
        Integer day = body.get("dayOfMonth") == null ? null : Integer.valueOf(body.get("dayOfMonth"));
        return Views.standingOrder(standingOrderService.amend(so, amount, day, body.get("endDate")));
    }

    private StandingOrder ownStandingOrder(Long id) {
        StandingOrder so = standingOrderService.find(id);
        if (!accountService.canAccess(so.getFromAccount())) {
            throw new AccessDeniedException("Not your standing order");
        }
        return so;
    }
}

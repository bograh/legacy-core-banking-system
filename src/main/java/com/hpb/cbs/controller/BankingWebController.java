package com.hpb.cbs.controller;

import com.hpb.cbs.dto.BeneficiaryRequest;
import com.hpb.cbs.dto.ExternalPaymentRequest;
import com.hpb.cbs.dto.StandingOrderRequest;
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
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Online banking pages for customers: payees, payments and standing orders (CBS-2491). The REST
 * endpoints in PaymentController stay for the mobile app.
 *
 * @author salvarez
 * @since 4.10
 */
@Controller
public class BankingWebController {

    @Autowired
    private AccountService accountService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private StandingOrderService standingOrderService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @ModelAttribute
    public void common(Model model) {
        model.addAttribute("bankName", bankName);
    }

    private Customer currentCustomer() {
        Customer c = accountService.findCustomerByUsername(SecurityUtils.currentUsername());
        if (c == null) {
            throw new AccessDeniedException("Online banking pages are for customers");
        }
        return c;
    }

    private List<Account> activeAccounts(Customer c) {
        List<Account> out = new ArrayList<Account>();
        for (Account a : accountService.getAccountsForUser(c.getUsername())) {
            if (a.isActive()) {
                out.add(a);
            }
        }
        return out;
    }

    private Beneficiary ownBeneficiary(Long id) {
        Beneficiary b = paymentService.findBeneficiary(id);
        if (!SecurityUtils.canActFor(b.getCustomer())) {
            throw new AccessDeniedException("Not your payee");
        }
        return b;
    }

    private StandingOrder ownStandingOrder(Long id) {
        StandingOrder so = standingOrderService.find(id);
        if (!accountService.canAccess(so.getFromAccount())) {
            throw new AccessDeniedException("Not your standing order");
        }
        return so;
    }

    // ------------------------------------------------------------------ payees

    @GetMapping("/payees")
    public String payees(@RequestParam(required = false) Long edit, Model model) {
        Customer c = currentCustomer();
        model.addAttribute("payees", paymentService.beneficiariesFor(c.getUsername()));
        if (edit != null) {
            model.addAttribute("editing", ownBeneficiary(edit));
        }
        return "banking/payees";
    }

    @PostMapping("/payees")
    public String addPayee(BeneficiaryRequest req, RedirectAttributes ra) {
        try {
            Beneficiary b = paymentService.addBeneficiary(currentCustomer(), req);
            ra.addFlashAttribute("message", "Payee " + StringUtils.defaultIfBlank(b.getNickname(), b.getAccountName())
                    + " added. Payments over 500.00 to a new payee are available after 24 hours.");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/payees";
    }

    @PostMapping("/payees/{id}")
    public String updatePayee(@PathVariable Long id, BeneficiaryRequest req, RedirectAttributes ra) {
        try {
            paymentService.updateBeneficiary(ownBeneficiary(id), req);
            ra.addFlashAttribute("message", "Payee updated");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/payees?edit=" + id;
        }
        return "redirect:/payees";
    }

    @PostMapping("/payees/{id}/delete")
    public String deletePayee(@PathVariable Long id, RedirectAttributes ra) {
        Beneficiary b = ownBeneficiary(id);
        for (StandingOrder so : standingOrderService.forUser(b.getCustomer().getUsername())) {
            if (so.getBeneficiary() != null && so.getBeneficiary().getId().equals(id)
                    && (StandingOrder.ACTIVE.equals(so.getStatus()) || StandingOrder.PAUSED.equals(so.getStatus()))) {
                ra.addFlashAttribute("error", "Cancel standing order " + so.getId() + " to this payee first");
                return "redirect:/payees";
            }
        }
        paymentService.deleteBeneficiary(b);
        ra.addFlashAttribute("message", "Payee deleted");
        return "redirect:/payees";
    }

    // ---------------------------------------------------------------- payments

    @GetMapping("/payments")
    public String payments(@RequestParam(required = false) Long payee, Model model) {
        Customer c = currentCustomer();
        model.addAttribute("accounts", activeAccounts(c));
        model.addAttribute("payees", paymentService.beneficiariesFor(c.getUsername()));
        model.addAttribute("selectedPayee", payee);
        model.addAttribute("payments", paymentService.paymentsFor(c.getUsername()));
        model.addAttribute("requestId", UUID.randomUUID().toString());
        return "banking/payments";
    }

    @PostMapping("/payments")
    public String pay(@RequestParam String fromAccount, @RequestParam Long beneficiaryId,
                      @RequestParam BigDecimal amount, @RequestParam(required = false) String reference,
                      @RequestParam(required = false) String requestId, RedirectAttributes ra) {
        try {
            Account from = accountService.findAccount(fromAccount);
            if (!accountService.canAccess(from)) {
                throw new AccessDeniedException("You can only pay from your own accounts");
            }
            ownBeneficiary(beneficiaryId);
            ExternalPaymentRequest req = new ExternalPaymentRequest();
            req.setRequestId(requestId);
            req.setFromAccount(fromAccount);
            req.setBeneficiaryId(beneficiaryId);
            req.setAmount(amount);
            req.setReference(StringUtils.trimToNull(reference));
            ExternalPayment p = paymentService.sendExternal(req, SecurityUtils.currentUsername());
            if (ExternalPayment.HELD.equals(p.getStatus())) {
                ra.addFlashAttribute("message", "Payment " + p.getPaymentRef() + " of " + p.getAmount()
                        + " is waiting for approval by the bank. Nothing has been taken from your account yet.");
            } else {
                ra.addFlashAttribute("message", "Payment " + p.getPaymentRef() + " of " + p.getAmount()
                        + " sent. Value date " + p.getValueDate() + ".");
            }
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/payments";
    }

    // --------------------------------------------------------- standing orders

    @GetMapping("/standing-orders")
    public String standingOrders(@RequestParam(required = false) Long edit, Model model) {
        Customer c = currentCustomer();
        model.addAttribute("orders", standingOrderService.forUser(c.getUsername()));
        model.addAttribute("accounts", activeAccounts(c));
        model.addAttribute("payees", paymentService.beneficiariesFor(c.getUsername()));
        model.addAttribute("monthly", standingOrderService.monthlyCommitment(c.getUsername()));
        if (edit != null) {
            model.addAttribute("editing", ownStandingOrder(edit));
        }
        return "banking/standing-orders";
    }

    @PostMapping("/standing-orders")
    public String createStandingOrder(StandingOrderRequest req, RedirectAttributes ra) {
        try {
            if (!accountService.canAccess(accountService.findAccount(req.getFromAccount()))) {
                throw new AccessDeniedException("Not your account");
            }
            req.setToAccount(StringUtils.trimToNull(req.getToAccount()));
            req.setStartDate(StringUtils.trimToNull(req.getStartDate()));
            req.setEndDate(StringUtils.trimToNull(req.getEndDate()));
            StandingOrder so = standingOrderService.create(req);
            ra.addFlashAttribute("message", "Standing order " + so.getId() + " set up. First payment on "
                    + so.getNextRunDate() + ".");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", "Please check the dates (yyyy-mm-dd) and amount");
        }
        return "redirect:/standing-orders";
    }

    @PostMapping("/standing-orders/{id}/{action:pause|resume|cancel}")
    public String changeStandingOrder(@PathVariable Long id, @PathVariable String action, RedirectAttributes ra) {
        try {
            StandingOrder so = ownStandingOrder(id);
            if ("pause".equals(action)) {
                standingOrderService.pause(so);
            } else if ("resume".equals(action)) {
                so = standingOrderService.resume(so);
                ra.addFlashAttribute("message", "Standing order " + id + " resumed. Next payment on "
                        + so.getNextRunDate() + ".");
                return "redirect:/standing-orders";
            } else {
                standingOrderService.cancel(so);
            }
            ra.addFlashAttribute("message", "Standing order " + id + " " + ("pause".equals(action) ? "paused" : "cancelled"));
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/standing-orders";
    }

    @PostMapping("/standing-orders/{id}/amend")
    public String amendStandingOrder(@PathVariable Long id, @RequestParam(required = false) BigDecimal amount,
                                     @RequestParam(required = false) Integer dayOfMonth,
                                     @RequestParam(required = false) String endDate, RedirectAttributes ra) {
        try {
            standingOrderService.amend(ownStandingOrder(id), amount, dayOfMonth, endDate);
            ra.addFlashAttribute("message", "Standing order " + id + " changed");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (RuntimeException e) {
            ra.addFlashAttribute("error", "Please check the end date (yyyy-mm-dd)");
        }
        return "redirect:/standing-orders";
    }
}

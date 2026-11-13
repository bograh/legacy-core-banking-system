package com.hpb.cbs.controller;

import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.BulkPaymentBatch;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.BulkPaymentService;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Bulk payment upload and tracking for business customers; staff see all files (CBS-2511).
 */
@Controller
public class BulkPaymentWebController {

    @Autowired
    private BulkPaymentService bulkPaymentService;

    @Autowired
    private AccountService accountService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    private BulkPaymentBatch visible(String batchRef) {
        BulkPaymentBatch b = bulkPaymentService.find(batchRef);
        if (!accountService.canAccess(b.getAccount())) {
            throw new AccessDeniedException("Not your file");
        }
        return b;
    }

    @GetMapping("/bulk-payments")
    public String list(Model model) {
        model.addAttribute("bankName", bankName);
        boolean staff = SecurityUtils.isStaff();
        model.addAttribute("staff", staff);
        model.addAttribute("batches", staff ? bulkPaymentService.recent()
                : bulkPaymentService.forUser(SecurityUtils.currentUsername()));
        if (!staff) {
            List<Account> accounts = new ArrayList<Account>();
            for (Account a : accountService.getAccountsForUser(SecurityUtils.currentUsername())) {
                if (a.isActive()) {
                    accounts.add(a);
                }
            }
            model.addAttribute("accounts", accounts);
        }
        return "banking/bulk-payments";
    }

    @GetMapping("/bulk-payments/{batchRef}")
    public String batch(@PathVariable String batchRef, Model model) {
        BulkPaymentBatch b = visible(batchRef);
        model.addAttribute("bankName", bankName);
        model.addAttribute("batch", b);
        model.addAttribute("lines", bulkPaymentService.lines(b));
        return "banking/bulk-batch";
    }

    /** multipart: the CSRF token travels in the query string (see the form) */
    @PostMapping("/bulk-payments")
    public String upload(@RequestParam String fromAccount, @RequestParam("file") MultipartFile file,
                         RedirectAttributes ra) {
        try {
            if (!accountService.canAccess(accountService.findAccount(fromAccount))) {
                throw new AccessDeniedException("Not your account");
            }
            if (file.isEmpty()) {
                throw new BankingException("Choose a CSV file");
            }
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            BulkPaymentBatch b = bulkPaymentService.upload(fromAccount, file.getOriginalFilename(), content);
            ra.addFlashAttribute("message", "File " + b.getBatchRef() + " received: " + b.getLineCount()
                    + " payments, total " + b.getTotalAmount() + ". It will be paid once the bank approves it.");
            return "redirect:/bulk-payments/" + b.getBatchRef();
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        } catch (IOException e) {
            ra.addFlashAttribute("error", "Could not read the file");
        }
        return "redirect:/bulk-payments";
    }

    @PostMapping("/bulk-payments/{batchRef}/retry")
    public String retry(@PathVariable String batchRef, RedirectAttributes ra) {
        visible(batchRef);
        try {
            bulkPaymentService.retry(batchRef);
            ra.addFlashAttribute("message", "Batch " + batchRef + " will be retried within two minutes");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/bulk-payments/" + batchRef;
    }
}

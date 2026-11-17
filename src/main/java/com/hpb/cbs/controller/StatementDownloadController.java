package com.hpb.cbs.controller;

import com.hpb.cbs.dto.StatementDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AccountService;
import com.hpb.cbs.service.StatementExportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * Statement downloads (CBS-2494). format=csv for spreadsheets, format=print for a page the browser
 * can print or save as PDF.
 */
@Controller
public class StatementDownloadController {

    @Autowired
    private AccountService accountService;

    @Autowired
    private StatementExportService exportService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @GetMapping(value = "/accounts/{accountNumber}/statement/download", params = "format=csv")
    @ResponseBody
    public ResponseEntity<byte[]> csv(@PathVariable String accountNumber,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        StatementDTO stmt = exportService.statement(own(accountNumber), from, to);
        String name = "statement-" + accountNumber + "-" + from + "-" + to + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(exportService.toCsv(stmt).getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping(value = "/accounts/{accountNumber}/statement/download", params = "format=print")
    public String print(@PathVariable String accountNumber,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        Model model, RedirectAttributes ra) {
        try {
            model.addAttribute("stmt", exportService.statement(own(accountNumber), from, to));
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/accounts/" + accountNumber;
        }
        model.addAttribute("bankName", bankName);
        return "statement-print";
    }

    private Account own(String accountNumber) {
        Account account = accountService.findAccount(accountNumber);
        if (!accountService.canAccess(account)) {
            throw new AccessDeniedException("Not your account");
        }
        return account;
    }
}

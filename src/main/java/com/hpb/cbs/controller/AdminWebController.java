package com.hpb.cbs.controller;

import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AmlService;
import com.hpb.cbs.service.EodService;
import com.hpb.cbs.service.GeneralLedgerService;
import com.hpb.cbs.service.ReconciliationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/**
 * Back-office JSP pages for compliance (AML) and finance (EOD / GL).
 */
@Controller
public class AdminWebController {

    @Autowired
    private AmlService amlService;

    @Autowired
    private EodService eodService;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @Autowired
    private ReconciliationService reconciliationService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @GetMapping("/admin/aml")
    public String aml(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("alerts", amlService.recentAlerts());
        return "admin/aml";
    }

    @PostMapping("/admin/aml/{id}/review")
    public String review(@PathVariable Long id, @RequestParam String outcome, RedirectAttributes ra) {
        try {
            amlService.review(id, outcome);
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/aml";
    }

    @GetMapping("/admin/eod")
    public String eod(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("runs", eodService.recentRuns());
        model.addAttribute("tb", generalLedgerService.trialBalance(LocalDate.now()));
        model.addAttribute("recon", generalLedgerService.depositsReconciliation(LocalDate.now()));
        return "admin/eod";
    }

    @PostMapping("/admin/eod/run")
    public String runEod(RedirectAttributes ra) {
        int posted = eodService.runEndOfDay(LocalDate.now()).getTransactionsPosted();
        ra.addFlashAttribute("message", "End of day complete: " + posted + " transactions posted");
        return "redirect:/admin/eod";
    }

    @GetMapping("/admin/recon")
    public String recon(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("runs", reconciliationService.recentRuns());
        model.addAttribute("breaks", reconciliationService.openBreaks());
        model.addAttribute("openCount", reconciliationService.openBreakCount());
        return "admin/recon";
    }

    @PostMapping("/admin/recon/run")
    public String runRecon(RedirectAttributes ra) {
        int n = reconciliationService.run(LocalDate.now()).getBreaksFound();
        ra.addFlashAttribute("message", "Reconciliation complete: " + n + " breaks");
        return "redirect:/admin/recon";
    }

    @PostMapping("/admin/recon/breaks/{id}/resolve")
    public String resolveBreak(@PathVariable Long id, @RequestParam String note, RedirectAttributes ra) {
        try {
            reconciliationService.resolve(id, note);
            ra.addFlashAttribute("message", "Break #" + id + " resolved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/recon";
    }
}

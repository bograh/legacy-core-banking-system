package com.hpb.cbs.controller;

import com.hpb.cbs.entity.AmlCase;
import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.AmlCaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Compliance: AML cases (CBS-2515). Under /admin, so ADMIN only.
 */
@Controller
public class AmlCaseController {

    @Autowired
    private AmlCaseService caseService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @PostMapping("/admin/aml/{alertId}/escalate")
    public String escalate(@PathVariable Long alertId, RedirectAttributes ra) {
        try {
            AmlCase c = caseService.escalate(alertId);
            ra.addFlashAttribute("message", "Alert " + alertId + " added to case " + c.getCaseRef());
            return "redirect:/admin/aml/cases/" + c.getId();
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/aml";
        }
    }

    @GetMapping("/admin/aml/cases")
    public String cases(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("cases", caseService.recent());
        return "admin/aml-cases";
    }

    @GetMapping("/admin/aml/cases/{id}")
    public String amlCase(@PathVariable Long id, Model model) {
        AmlCase c = caseService.find(id);
        model.addAttribute("bankName", bankName);
        model.addAttribute("amlCase", c);
        model.addAttribute("alerts", caseService.alerts(c));
        model.addAttribute("notes", caseService.notes(c));
        return "admin/aml-case";
    }

    @PostMapping("/admin/aml/cases/{id}/{action:assign|note|close|sar}")
    public String act(@PathVariable Long id, @PathVariable String action, @RequestParam String text,
                      RedirectAttributes ra) {
        try {
            switch (action) {
                case "assign":
                    caseService.assign(id, text);
                    break;
                case "note":
                    caseService.addNote(id, text);
                    break;
                case "close":
                    caseService.close(id, text);
                    break;
                default:
                    ApprovalRequest r = caseService.requestSar(id, text);
                    ra.addFlashAttribute("message", "SAR sent to the MLRO for approval (request #" + r.getId() + ")");
                    return "redirect:/admin/aml/cases/" + id;
            }
            ra.addFlashAttribute("message", "Saved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/aml/cases/" + id;
    }
}

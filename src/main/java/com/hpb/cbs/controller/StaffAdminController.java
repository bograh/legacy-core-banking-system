package com.hpb.cbs.controller;

import com.hpb.cbs.entity.StaffUser;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.service.StaffDirectory;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

/**
 * Staff user administration (/admin, ADMIN only) and password change for staff (CBS-2519).
 */
@Controller
public class StaffAdminController {

    @Autowired
    private StaffDirectory staffDirectory;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    @GetMapping("/admin/staff")
    public String staff(@RequestParam(required = false) Long edit, Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("users", staffDirectory.all());
        model.addAttribute("roleLimits", StaffDirectory.ROLE_LIMITS);
        if (edit != null) {
            model.addAttribute("editing", staffDirectory.find(edit));
        }
        return "admin/staff";
    }

    @PostMapping("/admin/staff")
    public String create(@RequestParam String username, @RequestParam(required = false) String fullName,
                         @RequestParam String role, @RequestParam(required = false) String approvalLimit,
                         RedirectAttributes ra) {
        try {
            String temporary = staffDirectory.create(username, fullName, role, limit(approvalLimit));
            ra.addFlashAttribute("message", "User " + username.trim().toLowerCase() + " created. Temporary password: "
                    + temporary + " (give it to them in person; they must change it at first login)");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/staff";
    }

    @PostMapping("/admin/staff/{id}")
    public String update(@PathVariable Long id, @RequestParam(required = false) String fullName,
                         @RequestParam String role, @RequestParam(required = false) String approvalLimit,
                         RedirectAttributes ra) {
        try {
            staffDirectory.update(id, fullName, role, limit(approvalLimit));
            ra.addFlashAttribute("message", "Saved");
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/staff?edit=" + id;
        }
        return "redirect:/admin/staff";
    }

    @PostMapping("/admin/staff/{id}/status")
    public String status(@PathVariable Long id, @RequestParam String status, RedirectAttributes ra) {
        try {
            StaffUser u = staffDirectory.setStatus(id, status);
            ra.addFlashAttribute("message", u.getUsername() + " is now " + u.getStatus());
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/staff";
    }

    @PostMapping("/admin/staff/{id}/reset-password")
    public String reset(@PathVariable Long id, RedirectAttributes ra) {
        try {
            String temporary = staffDirectory.resetPassword(id);
            ra.addFlashAttribute("message", "Temporary password for " + staffDirectory.find(id).getUsername() + ": "
                    + temporary);
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/staff";
    }

    private static BigDecimal limit(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            BigDecimal b = new BigDecimal(value.trim().replace(",", ""));
            if (b.signum() < 0) {
                throw new BankingException("The approval limit cannot be negative");
            }
            return b.setScale(2, BigDecimal.ROUND_HALF_UP);
        } catch (NumberFormatException e) {
            throw new BankingException("The approval limit must be a number");
        }
    }

    // ----------------------------------------------------- own password

    @GetMapping("/staff/password")
    public String passwordForm(Model model) {
        model.addAttribute("bankName", bankName);
        model.addAttribute("forced", staffDirectory.mustChangePassword(SecurityUtils.currentUsername()));
        return "admin/password";
    }

    @PostMapping("/staff/password")
    public String changePassword(@RequestParam String current, @RequestParam String replacement,
                                 @RequestParam String confirm, RedirectAttributes ra) {
        try {
            if (!replacement.equals(confirm)) {
                throw new BankingException("The new passwords do not match");
            }
            staffDirectory.changeOwnPassword(current, replacement);
            ra.addFlashAttribute("message", "Password changed");
            return "redirect:/teller";
        } catch (BankingException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/staff/password";
        }
    }
}

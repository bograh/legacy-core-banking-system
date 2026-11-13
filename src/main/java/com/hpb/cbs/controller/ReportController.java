package com.hpb.cbs.controller;

import com.hpb.cbs.service.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

/**
 * Finance and risk reports (CBS-2523). Under /admin, so ADMIN only.
 */
@Controller
public class ReportController {

    @Autowired
    private ReportService reportService;

    @Value("${cbs.bank.name:Harbor Point Bank}")
    private String bankName;

    private Map<String, Object> build(String report, LocalDate asOf) {
        switch (report) {
            case "liquidity": return reportService.liquidity(asOf);
            case "arrears": return reportService.arrearsAgeing(asOf);
            case "dormant": return reportService.dormantBalances(asOf);
            default: return reportService.trialBalance(asOf);
        }
    }

    @GetMapping("/admin/reports")
    public String reports(@RequestParam(defaultValue = "trial") String report,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
                          Model model) {
        LocalDate date = asOf == null ? LocalDate.now() : asOf;
        model.addAttribute("bankName", bankName);
        model.addAttribute("report", report);
        model.addAttribute("asOf", date);
        model.addAttribute("data", build(report, date));
        return "admin/reports";
    }

    @GetMapping(value = "/admin/reports", params = "format=csv")
    @ResponseBody
    public ResponseEntity<byte[]> csv(@RequestParam(defaultValue = "trial") String report,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        LocalDate date = asOf == null ? LocalDate.now() : asOf;
        String body = reportService.toCsv(build(report, date));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + report + "-" + date + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}

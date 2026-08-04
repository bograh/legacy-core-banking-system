package com.hpb.cbs.controller;

import com.hpb.cbs.entity.ReconBreak;
import com.hpb.cbs.entity.ReconRun;
import com.hpb.cbs.service.ReconciliationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Finance: daily reconciliation runs and breaks.
 */
@RestController
@RequestMapping("/api/admin/recon")
public class ReconController {

    @Autowired
    private ReconciliationService reconciliationService;

    @PostMapping("/run")
    public ReconRun run(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reconciliationService.run(date == null ? LocalDate.now() : date);
    }

    @GetMapping("/runs")
    public List<ReconRun> runs() {
        return reconciliationService.recentRuns();
    }

    @GetMapping("/breaks")
    public List<ReconBreak> breaks(@RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return date == null ? reconciliationService.openBreaks() : reconciliationService.breaksFor(date);
    }

    @PostMapping("/breaks/{id}/resolve")
    public ReconBreak resolve(@PathVariable Long id, @RequestParam String note) {
        return reconciliationService.resolve(id, note);
    }
}

package com.hpb.cbs.controller;

import com.hpb.cbs.entity.EodRun;
import com.hpb.cbs.service.EodService;
import com.hpb.cbs.service.GeneralLedgerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Finance / back-office: end of day, trial balance and reconciliation.
 */
@RestController
@RequestMapping("/api/admin")
public class EodController {

    @Autowired
    private EodService eodService;

    @Autowired
    private GeneralLedgerService generalLedgerService;

    @PostMapping("/eod/run")
    public EodRun run(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return eodService.runEndOfDay(date == null ? LocalDate.now() : date);
    }

    @GetMapping("/eod/runs")
    public List<EodRun> runs() {
        return eodService.recentRuns();
    }

    @GetMapping("/gl/trial-balance")
    public Map<String, Object> trialBalance(@RequestParam(required = false)
                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return generalLedgerService.trialBalance(asOf == null ? LocalDate.now() : asOf);
    }

    @GetMapping("/gl/reconciliation")
    public Map<String, Object> reconciliation(@RequestParam(required = false)
                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return generalLedgerService.depositsReconciliation(date == null ? LocalDate.now() : date);
    }
}

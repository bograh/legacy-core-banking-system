package com.hpb.cbs.controller;

import com.hpb.cbs.entity.AuditLog;
import com.hpb.cbs.entity.InterestRun;
import com.hpb.cbs.service.AuditService;
import com.hpb.cbs.service.InterestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Back-office endpoints used by the ops team.
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    @Autowired
    private AuditService auditService;

    @Autowired
    private InterestService interestService;

    @GetMapping("/audit")
    public List<AuditLog> recentAudit() {
        return auditService.recent();
    }

    @GetMapping("/audit/{entityType}/{entityId}")
    public List<AuditLog> auditForEntity(@PathVariable String entityType, @PathVariable Long entityId) {
        return auditService.forEntity(entityType.toUpperCase(), entityId);
    }

    /**
     * Manual re-run, used when the scheduled job failed (e.g. DB maintenance window).
     */
    @PostMapping("/interest/run")
    public ResponseEntity<?> runInterest() {
        log.info("Manual interest run requested");
        InterestRun run = interestService.runMonthlyInterest();
        if (run == null) {
            Map<String, String> body = Collections.singletonMap("status", "ALREADY_PROCESSED");
            return ResponseEntity.ok(body);
        }
        return ResponseEntity.ok(run);
    }

    @GetMapping("/interest/runs")
    public List<InterestRun> interestRuns() {
        return interestService.recentRuns();
    }
}

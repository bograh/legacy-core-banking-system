package com.hpb.cbs.controller;

import com.hpb.cbs.entity.ApprovalRequest;
import com.hpb.cbs.service.ApprovalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Staff only (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/approvals")
public class ApprovalController {

    @Autowired
    private ApprovalService approvalService;

    @GetMapping
    public List<ApprovalRequest> pending() {
        return approvalService.pending();
    }

    @GetMapping("/recent")
    public List<ApprovalRequest> recent() {
        return approvalService.recent();
    }

    @PostMapping("/{id}/approve")
    public ApprovalRequest approve(@PathVariable Long id, @RequestParam(required = false) String comment) {
        return approvalService.approve(id, comment);
    }

    @PostMapping("/{id}/reject")
    public ApprovalRequest reject(@PathVariable Long id, @RequestParam(required = false) String comment) {
        return approvalService.reject(id, comment);
    }
}

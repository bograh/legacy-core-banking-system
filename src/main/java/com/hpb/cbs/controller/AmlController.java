package com.hpb.cbs.controller;

import com.hpb.cbs.entity.AmlAlert;
import com.hpb.cbs.service.AmlService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/aml")
public class AmlController {

    @Autowired
    private AmlService amlService;

    @GetMapping("/alerts")
    public List<AmlAlert> alerts(@RequestParam(defaultValue = "false") boolean all) {
        return all ? amlService.recentAlerts() : amlService.openAlerts();
    }

    @PostMapping("/alerts/{id}/review")
    public AmlAlert review(@PathVariable Long id, @RequestParam String outcome) {
        return amlService.review(id, outcome);
    }
}

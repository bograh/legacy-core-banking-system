package com.hpb.cbs.controller;

import com.hpb.cbs.dto.Views;
import com.hpb.cbs.entity.AccountHold;
import com.hpb.cbs.service.HoldService;
import com.hpb.cbs.util.DateUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Staff only (see SecurityConfig).
 */
@RestController
@RequestMapping("/api/holds")
public class HoldController {

    @Autowired
    private HoldService holdService;

    @GetMapping
    public List<Map<String, Object>> list(@RequestParam String accountNumber) {
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (AccountHold h : holdService.holdsFor(accountNumber)) {
            out.add(Views.hold(h));
        }
        return out;
    }

    @PostMapping
    public Map<String, Object> place(@RequestBody Map<String, String> body) {
        String expiry = body.get("expiryDate");
        AccountHold h = holdService.placeHold(body.get("accountNumber"), new BigDecimal(body.get("amount")),
                body.get("holdType"), body.get("reason"), StringUtils.isBlank(expiry) ? null : DateUtil.parse(expiry));
        return Views.hold(h);
    }

    @PostMapping("/{id}/release")
    public Map<String, Object> release(@PathVariable Long id) {
        return Views.hold(holdService.release(id));
    }
}

package com.hpb.cbs.controller;

import com.hpb.cbs.entity.BankHoliday;
import com.hpb.cbs.service.BusinessCalendar;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bank holiday calendar (Operations).
 */
@RestController
@RequestMapping("/api/admin/calendar")
public class CalendarController {

    @Autowired
    private BusinessCalendar calendar;

    @GetMapping
    public List<BankHoliday> holidays(@RequestParam(required = false) Integer year) {
        return calendar.holidays(year == null ? calendar.today().getYear() : year);
    }

    @PostMapping
    public BankHoliday add(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                           @RequestParam String name) {
        return calendar.addHoliday(date, name);
    }

    @GetMapping("/business-day")
    public Map<String, Object> businessDay(@RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate d = date == null ? calendar.today() : date;
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        m.put("date", d.toString());
        m.put("businessDay", calendar.isBusinessDay(d));
        m.put("nextBusinessDay", calendar.nextBusinessDay(d).toString());
        return m;
    }
}

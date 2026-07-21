package com.hpb.cbs.service;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(SpringRunner.class)
@SpringBootTest
public class BusinessCalendarTest {

    @Autowired
    private BusinessCalendar calendar;

    private Date at(String isoLocal) {
        return Date.from(LocalDateTime.parse(isoLocal).atZone(calendar.zone()).toInstant());
    }

    @Test
    public void weekendsAndHolidaysAreNotBusinessDays() {
        assertFalse(calendar.isBusinessDay(LocalDate.of(2026, 11, 14)));
        assertFalse(calendar.isBusinessDay(LocalDate.of(2026, 12, 25)));
        assertTrue(calendar.isBusinessDay(LocalDate.of(2026, 11, 13)));
    }

    @Test
    public void fridayRollsToMonday() {
        assertEquals(LocalDate.of(2026, 11, 16), calendar.nextBusinessDay(LocalDate.of(2026, 11, 13)));
    }

    @Test
    public void midweekHolidayIsSkipped() {
        assertEquals(LocalDate.of(2026, 11, 12), calendar.nextBusinessDay(LocalDate.of(2026, 11, 10)));
        assertEquals(LocalDate.of(2026, 11, 27), calendar.nextBusinessDay(LocalDate.of(2026, 11, 25)));
    }

    @Test
    public void holidayOnFridaySkipsTheWeekend() {
        assertEquals(LocalDate.of(2026, 12, 28), calendar.nextBusinessDay(LocalDate.of(2026, 12, 24)));
    }

    @Test
    public void branchCutoff() {
        assertEquals(LocalDate.of(2026, 11, 17), calendar.branchValueDate(at("2026-11-17T16:59:00")));
        assertEquals(LocalDate.of(2026, 11, 18), calendar.branchValueDate(at("2026-11-17T17:00:00")));
    }

    @Test
    public void paymentsSubmittedAtTheWeekendSettleMonday() {
        assertEquals(LocalDate.of(2026, 11, 16), calendar.paymentValueDate(at("2026-11-14T10:00:00")));
        assertEquals(LocalDate.of(2026, 11, 16), calendar.paymentValueDate(at("2026-11-13T15:45:00")));
    }
}

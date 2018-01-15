package com.hpb.cbs.util;

import org.junit.Test;

import java.time.LocalDate;
import java.util.Date;

import static org.junit.Assert.assertEquals;

public class DateUtilTest {

    @Test
    public void daysInMonthHandlesLeapYear() {
        assertEquals(29, DateUtil.daysInMonth(DateUtil.parse("2024-02-10")));
        assertEquals(28, DateUtil.daysInMonth(DateUtil.parse("2023-02-10")));
        assertEquals(31, DateUtil.daysInMonth(DateUtil.parse("2023-12-31")));
    }

    @Test
    public void previousPeriodRollsOverYear() {
        assertEquals("2022-12", DateUtil.previousPeriod(DateUtil.parse("2023-01-15")));
        assertEquals("2023-06", DateUtil.previousPeriod(DateUtil.parse("2023-07-01")));
    }

    @Test
    public void formatAndParseRoundTrip() {
        Date d = DateUtil.parse("2019-04-30");
        assertEquals("2019-04-30", DateUtil.format(d));
    }

    @Test
    public void formatNullIsEmpty() {
        assertEquals("", DateUtil.format(null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseRejectsGarbage() {
        DateUtil.parse("30/04/2019");
    }

    @Test
    public void localDateConversion() {
        LocalDate ld = LocalDate.of(2021, 3, 14);
        assertEquals(ld, DateUtil.toLocalDate(DateUtil.fromLocalDate(ld)));
    }
}

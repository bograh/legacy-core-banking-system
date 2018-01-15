package com.hpb.cbs.util;

import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;

public class InterestCalculatorTest {

    @Test
    public void thirtyDayMonth() {
        // 10,000 at 3.65% = 1.00 per day
        assertEquals(new BigDecimal("30.00"),
                InterestCalculator.monthlyInterest(new BigDecimal("10000.00"), 0.0365, 30));
    }

    @Test
    public void thirtyOneDayMonth() {
        assertEquals(new BigDecimal("31.00"),
                InterestCalculator.monthlyInterest(new BigDecimal("10000.00"), 0.0365, 31));
    }

    @Test
    public void zeroBalanceEarnsNothing() {
        assertEquals(MoneyUtil.ZERO, InterestCalculator.monthlyInterest(BigDecimal.ZERO, 0.03, 30));
    }

    @Test
    public void negativeBalanceEarnsNothing() {
        assertEquals(MoneyUtil.ZERO, InterestCalculator.monthlyInterest(new BigDecimal("-50.00"), 0.03, 30));
    }

    @Test
    public void zeroRateEarnsNothing() {
        assertEquals(MoneyUtil.ZERO, InterestCalculator.monthlyInterest(new BigDecimal("5000.00"), 0.0, 30));
    }
}

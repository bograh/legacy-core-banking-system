package com.hpb.cbs.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Simple daily-accrual interest, posted monthly. Actual/365.
 *
 * @author j.okafor
 */
public class InterestCalculator {

    /**
     * @param balance      closing balance
     * @param annualRate   e.g. 0.025 for 2.5%
     * @param daysInPeriod number of days to accrue for
     */
    public static BigDecimal monthlyInterest(BigDecimal balance, double annualRate, int daysInPeriod) {
        if (balance == null || balance.signum() <= 0 || annualRate <= 0) {
            return MoneyUtil.ZERO;
        }
        double daily = balance.doubleValue() * annualRate / Constants.DAYS_IN_YEAR;
        double interest = daily * daysInPeriod;
        return BigDecimal.valueOf(interest).setScale(2, RoundingMode.HALF_EVEN);
    }

    // Old compound formula, replaced in 2.4 after product team decided on simple interest
    // public static BigDecimal compound(BigDecimal p, double r, int n) {
    //     return p.multiply(BigDecimal.valueOf(Math.pow(1 + r / 12, n))).subtract(p);
    // }
}

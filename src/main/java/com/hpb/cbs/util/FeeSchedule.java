package com.hpb.cbs.util;

import java.math.BigDecimal;

/**
 * Configured in legacy-context.xml.
 */
public class FeeSchedule {

    private BigDecimal overdraftFee;
    private BigDecimal monthlyMaintenanceFee;
    private int freeTransactionsPerMonth;

    public BigDecimal getOverdraftFee() { return overdraftFee; }
    public void setOverdraftFee(BigDecimal overdraftFee) { this.overdraftFee = overdraftFee; }
    public BigDecimal getMonthlyMaintenanceFee() { return monthlyMaintenanceFee; }
    public void setMonthlyMaintenanceFee(BigDecimal monthlyMaintenanceFee) { this.monthlyMaintenanceFee = monthlyMaintenanceFee; }
    public int getFreeTransactionsPerMonth() { return freeTransactionsPerMonth; }
    public void setFreeTransactionsPerMonth(int freeTransactionsPerMonth) { this.freeTransactionsPerMonth = freeTransactionsPerMonth; }
}

package com.hpb.cbs.dto;

import java.math.BigDecimal;

public class StandingOrderRequest {

    private String fromAccount;
    private String toAccount;
    private Long beneficiaryId;
    private BigDecimal amount;
    private int dayOfMonth;
    /** yyyy-MM-dd, optional (defaults to today) */
    private String startDate;
    /** yyyy-MM-dd, optional */
    private String endDate;
    private String reference;

    public String getFromAccount() { return fromAccount; }
    public void setFromAccount(String fromAccount) { this.fromAccount = fromAccount; }
    public String getToAccount() { return toAccount; }
    public void setToAccount(String toAccount) { this.toAccount = toAccount; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public void setBeneficiaryId(Long beneficiaryId) { this.beneficiaryId = beneficiaryId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public int getDayOfMonth() { return dayOfMonth; }
    public void setDayOfMonth(int dayOfMonth) { this.dayOfMonth = dayOfMonth; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
}

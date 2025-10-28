package com.hpb.cbs.dto;

import javax.validation.constraints.NotBlank;

/**
 * Teller deposit / withdrawal request.
 */
public class TransactionRequest {

    @NotBlank
    private String accountNumber;

    private double amount;

    private String remarks;

    private String channel = "BRANCH";

    public TransactionRequest() {
    }

    public TransactionRequest(String accountNumber, double amount, String remarks) {
        this.accountNumber = accountNumber;
        this.amount = amount;
        this.remarks = remarks;
    }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}

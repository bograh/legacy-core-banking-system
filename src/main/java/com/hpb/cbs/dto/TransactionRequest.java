package com.hpb.cbs.dto;

import javax.validation.constraints.NotBlank;

/**
 * Teller deposit / withdrawal request.
 */
public class TransactionRequest {

    @NotBlank
    private String accountNumber;

    private double amount;

    private String channel = "BRANCH";

    public TransactionRequest() {
    }

    public TransactionRequest(String accountNumber, double amount) {
        this.accountNumber = accountNumber;
        this.amount = amount;
    }

    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}

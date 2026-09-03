package com.hpb.cbs.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hpb.cbs.entity.AccountTransaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

public class TransactionDTO {

    private String reference;
    private String type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String description;
    private String counterpartyAccount;
    private String channel;
    private boolean reversed;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Date date;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate valueDate;

    public static TransactionDTO from(AccountTransaction t) {
        TransactionDTO d = new TransactionDTO();
        d.reference = t.getReference();
        d.type = t.getTxnType().name();
        d.amount = t.getAmount();
        d.balanceAfter = t.getBalanceAfter();
        d.description = t.getDescription();
        d.counterpartyAccount = t.getCounterpartyAccountNumber();
        d.channel = t.getChannel();
        d.date = t.getCreatedAt();
        d.valueDate = t.getValueDate();
        d.reversed = t.getReversedById() != null;
        return d;
    }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = balanceAfter; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCounterpartyAccount() { return counterpartyAccount; }
    public void setCounterpartyAccount(String counterpartyAccount) { this.counterpartyAccount = counterpartyAccount; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public Date getDate() { return date; }
    public void setDate(Date date) { this.date = date; }
    public LocalDate getValueDate() { return valueDate; }
    public boolean isReversed() { return reversed; }
    public void setReversed(boolean reversed) { this.reversed = reversed; }
    public void setValueDate(LocalDate valueDate) { this.valueDate = valueDate; }
}

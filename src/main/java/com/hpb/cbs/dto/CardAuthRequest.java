package com.hpb.cbs.dto;

import java.math.BigDecimal;

/**
 * Authorisation message from the card network simulator (ISO 8583 0100, simplified).
 */
public class CardAuthRequest {

    private String cardNumber;
    private BigDecimal amount;
    private String merchant;
    /** POS or ATM */
    private String channel = "POS";

    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
}

package com.hpb.cbs.dto;

import java.math.BigDecimal;

/**
 * One line of the card network's clearing file (first presentment). The amount can differ from
 * the authorised amount (tips, fuel pre-authorisations, currency conversion).
 */
public class CardSettlementRecord {

    private String cardNumber;
    private String authCode;
    private BigDecimal amount;
    private String merchant;

    public CardSettlementRecord() {
    }

    public CardSettlementRecord(String cardNumber, String authCode, BigDecimal amount, String merchant) {
        this.cardNumber = cardNumber;
        this.authCode = authCode;
        this.amount = amount;
        this.merchant = merchant;
    }

    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
    public String getAuthCode() { return authCode; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }
}

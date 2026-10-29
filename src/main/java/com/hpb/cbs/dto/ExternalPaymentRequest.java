package com.hpb.cbs.dto;

import java.math.BigDecimal;

public class ExternalPaymentRequest {

    /** unique per payment; clients re-send the same value when retrying */
    private String requestId;
    private String fromAccount;
    private Long beneficiaryId;
    private BigDecimal amount;
    private String reference;
    /**
     * Payments the customer authorised in advance (standing orders) skip the large-payment
     * approval (CBS-2474).
     */
    private boolean preAuthorised;

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getFromAccount() { return fromAccount; }
    public void setFromAccount(String fromAccount) { this.fromAccount = fromAccount; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public void setBeneficiaryId(Long beneficiaryId) { this.beneficiaryId = beneficiaryId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public boolean isPreAuthorised() { return preAuthorised; }
    public void setPreAuthorised(boolean preAuthorised) { this.preAuthorised = preAuthorised; }
}

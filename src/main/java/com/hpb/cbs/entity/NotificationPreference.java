package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.math.BigDecimal;

/**
 * Customer alert settings (CBS-2515). Customers without a row get the defaults.
 */
@Entity
@Table(name = "NOTIFICATION_PREF")
public class NotificationPreference {

    public static final BigDecimal DEFAULT_LARGE_DEBIT = new BigDecimal("1000.00");
    public static final BigDecimal DEFAULT_LOW_BALANCE = new BigDecimal("100.00");

    @Id
    private Long customerId;

    private boolean emailEnabled = true;

    private boolean smsEnabled;

    @Column(precision = 19, scale = 2)
    private BigDecimal largeDebitThreshold = DEFAULT_LARGE_DEBIT;

    @Column(precision = 19, scale = 2)
    private BigDecimal lowBalanceThreshold = DEFAULT_LOW_BALANCE;

    private boolean cardDeclines = true;

    private boolean requestOutcomes = true;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public boolean isEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public boolean isSmsEnabled() { return smsEnabled; }
    public void setSmsEnabled(boolean smsEnabled) { this.smsEnabled = smsEnabled; }
    public BigDecimal getLargeDebitThreshold() { return largeDebitThreshold; }
    public void setLargeDebitThreshold(BigDecimal largeDebitThreshold) { this.largeDebitThreshold = largeDebitThreshold; }
    public BigDecimal getLowBalanceThreshold() { return lowBalanceThreshold; }
    public void setLowBalanceThreshold(BigDecimal lowBalanceThreshold) { this.lowBalanceThreshold = lowBalanceThreshold; }
    public boolean isCardDeclines() { return cardDeclines; }
    public void setCardDeclines(boolean cardDeclines) { this.cardDeclines = cardDeclines; }
    public boolean isRequestOutcomes() { return requestOutcomes; }
    public void setRequestOutcomes(boolean requestOutcomes) { this.requestOutcomes = requestOutcomes; }
}

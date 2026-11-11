package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;

/**
 * Debit card linked to a deposit account.
 *
 * @author dlee
 * @since 4.3.2 (CBS-1820)
 */
@Entity
@Table(name = "CARD")
public class Card {

    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_BLOCKED = "BLOCKED";
    /** reported lost or stolen by the cardholder; permanent, a replacement is issued (CBS-2494) */
    public static final String STATUS_LOST = "LOST";
    public static final String FROZEN_BY_CARDHOLDER = "Frozen by cardholder";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // TODO CBS-1911: tokenise PAN before PCI audit
    @Column(unique = true, length = 19, nullable = false)
    private String cardNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCOUNT_ID", nullable = false)
    private Account account;

    @Column(length = 100)
    private String cardholderName;

    /** MM/yy as embossed on the card */
    @Column(length = 5)
    private String expiry;

    @Column(length = 10)
    private String status = STATUS_INACTIVE;

    @Column(precision = 19, scale = 2)
    private BigDecimal dailyLimit;

    @Column(length = 100)
    private String blockReason;

    @Temporal(TemporalType.DATE)
    private Date issuedDate;

    /** null for cards issued before 4.10, which allow online purchases */
    private Boolean onlineEnabled;

    private LocalDate travelFrom;

    private LocalDate travelTo;

    @Column(length = 100)
    private String travelNote;

    /** card number of the replacement, once reported lost */
    @Column(length = 19)
    private String replacedBy;

    public String getMaskedNumber() {
        if (cardNumber == null || cardNumber.length() < 4) {
            return cardNumber;
        }
        return "**** **** **** " + cardNumber.substring(cardNumber.length() - 4);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCardNumber() { return cardNumber; }
    public void setCardNumber(String cardNumber) { this.cardNumber = cardNumber; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public String getCardholderName() { return cardholderName; }
    public void setCardholderName(String cardholderName) { this.cardholderName = cardholderName; }
    public String getExpiry() { return expiry; }
    public void setExpiry(String expiry) { this.expiry = expiry; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getDailyLimit() { return dailyLimit; }
    public void setDailyLimit(BigDecimal dailyLimit) { this.dailyLimit = dailyLimit; }
    public String getBlockReason() { return blockReason; }
    public void setBlockReason(String blockReason) { this.blockReason = blockReason; }
    public Date getIssuedDate() { return issuedDate; }
    public void setIssuedDate(Date issuedDate) { this.issuedDate = issuedDate; }

    public boolean isOnlineEnabled() { return onlineEnabled == null || onlineEnabled; }
    public Boolean getOnlineEnabled() { return onlineEnabled; }
    public void setOnlineEnabled(Boolean onlineEnabled) { this.onlineEnabled = onlineEnabled; }
    public LocalDate getTravelFrom() { return travelFrom; }
    public void setTravelFrom(LocalDate travelFrom) { this.travelFrom = travelFrom; }
    public LocalDate getTravelTo() { return travelTo; }
    public void setTravelTo(LocalDate travelTo) { this.travelTo = travelTo; }
    public String getTravelNote() { return travelNote; }
    public void setTravelNote(String travelNote) { this.travelNote = travelNote; }
    public String getReplacedBy() { return replacedBy; }
    public void setReplacedBy(String replacedBy) { this.replacedBy = replacedBy; }

    public boolean isFrozenByCardholder() {
        return STATUS_BLOCKED.equals(status) && FROZEN_BY_CARDHOLDER.equals(blockReason);
    }
}

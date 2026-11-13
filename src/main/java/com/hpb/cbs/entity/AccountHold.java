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
import java.util.Date;

/**
 * Amount reserved on an account (garnishee orders, manual holds). Reduces available balance.
 *
 * @author rkumar
 * @since 2.1 (CBS-530)
 */
@Entity
@Table(name = "ACCOUNT_HOLD")
public class AccountHold {

    public static final String TYPE_LEGAL = "LEGAL";
    public static final String TYPE_MANUAL = "MANUAL";
    /** card authorisation awaiting settlement (CBS-2421); placed and released by the system */
    public static final String TYPE_CARD = "CARD";
    /** cheque deposit awaiting clearing (CBS-2506); placed and released by the system */
    public static final String TYPE_CHEQUE = "CHEQUE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCOUNT_ID", nullable = false)
    private Account account;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(length = 20)
    private String holdType;

    @Column(length = 200)
    private String reason;

    @Column(length = 10)
    private String status = "ACTIVE";

    @Column(length = 50)
    private String placedBy;

    @Temporal(TemporalType.TIMESTAMP)
    private Date placedAt;

    @Temporal(TemporalType.DATE)
    private Date expiryDate;

    @Column(length = 50)
    private String releasedBy;

    @Temporal(TemporalType.TIMESTAMP)
    private Date releasedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getHoldType() { return holdType; }
    public void setHoldType(String holdType) { this.holdType = holdType; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPlacedBy() { return placedBy; }
    public void setPlacedBy(String placedBy) { this.placedBy = placedBy; }
    public Date getPlacedAt() { return placedAt; }
    public void setPlacedAt(Date placedAt) { this.placedAt = placedAt; }
    public Date getExpiryDate() { return expiryDate; }
    public void setExpiryDate(Date expiryDate) { this.expiryDate = expiryDate; }
    public String getReleasedBy() { return releasedBy; }
    public void setReleasedBy(String releasedBy) { this.releasedBy = releasedBy; }
    public Date getReleasedAt() { return releasedAt; }
    public void setReleasedAt(Date releasedAt) { this.releasedAt = releasedAt; }
}

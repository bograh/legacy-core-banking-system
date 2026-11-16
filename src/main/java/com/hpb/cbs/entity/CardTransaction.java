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
 * Card network message. Since 4.8 a POS approval only places a hold (status AUTHORISED); the
 * account is debited when the network's clearing record arrives (SETTLED). ATM withdrawals are
 * debited at authorisation. Rows from before 4.8 have no status.
 */
@Entity
@Table(name = "CARD_TXN")
public class CardTransaction {

    public static final String AUTHORISED = "AUTHORISED";
    public static final String SETTLED = "SETTLED";
    public static final String EXPIRED = "EXPIRED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CARD_ID", nullable = false)
    private Card card;

    @Column(precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 100)
    private String merchant;

    /** POS or ATM */
    @Column(length = 5)
    private String channel;

    /** APPROVED / DECLINED */
    @Column(length = 10)
    private String result;

    @Column(length = 50)
    private String declineReason;

    @Column(length = 40)
    private String ledgerReference;

    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Column(length = 12)
    private String status;

    @Column(length = 6)
    private String authCode;

    /** ACCOUNT_HOLD placed for a POS authorisation */
    private Long holdId;

    @Column(precision = 19, scale = 2)
    private BigDecimal settledAmount;

    @Temporal(TemporalType.TIMESTAMP)
    private Date settledAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Card getCard() { return card; }
    public void setCard(Card card) { this.card = card; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getMerchant() { return merchant; }
    public void setMerchant(String merchant) { this.merchant = merchant; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getDeclineReason() { return declineReason; }
    public void setDeclineReason(String declineReason) { this.declineReason = declineReason; }
    public String getLedgerReference() { return ledgerReference; }
    public void setLedgerReference(String ledgerReference) { this.ledgerReference = ledgerReference; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAuthCode() { return authCode; }
    public void setAuthCode(String authCode) { this.authCode = authCode; }
    public Long getHoldId() { return holdId; }
    public void setHoldId(Long holdId) { this.holdId = holdId; }
    public BigDecimal getSettledAmount() { return settledAmount; }
    public void setSettledAmount(BigDecimal settledAmount) { this.settledAmount = settledAmount; }
    public Date getSettledAt() { return settledAt; }
    public void setSettledAt(Date settledAt) { this.settledAt = settledAt; }
}

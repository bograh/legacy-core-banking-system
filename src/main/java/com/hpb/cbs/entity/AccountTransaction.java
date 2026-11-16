package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

/**
 * Ledger entry. Table name kept as ACCT_TXN for compatibility with the reporting DB views.
 */
@Entity
@Table(name = "ACCT_TXN", indexes = {
        @Index(name = "IDX_TXN_ACCOUNT", columnList = "ACCOUNT_ID")
})
public class AccountTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCOUNT_ID", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private TransactionType txnType;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(length = 140)
    private String description;

    @Column(length = 40)
    private String reference;

    /** denormalised in 3.2 so statements don't need a self-join (CBS-1311) */
    @Column(length = 20)
    private String counterpartyAccountNumber;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(nullable = false)
    private Date createdAt;

    @Column(length = 50)
    private String createdBy;

    @Column(length = 10)
    private String channel;

    /** set by the end-of-day job once journal entries have been written */
    @Temporal(TemporalType.TIMESTAMP)
    private Date glPostedAt;

    /**
     * Date the entry counts from for interest and settlement (CBS-2410). Null on history booked
     * before 4.8, where the booking date applies.
     */
    @Column(name = "VALUE_DATE")
    private LocalDate valueDate;

    /** on a reversal entry: the entry it reverses (CBS-2415) */
    @Column(name = "REVERSAL_OF_ID")
    private Long reversalOfId;

    /** on a reversed entry: the reversal entry */
    @Column(name = "REVERSED_BY_ID")
    private Long reversedById;

    @PrePersist
    void defaultValueDate() {
        if (valueDate == null && createdAt != null) {
            valueDate = createdAt.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public TransactionType getTxnType() { return txnType; }
    public void setTxnType(TransactionType txnType) { this.txnType = txnType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = balanceAfter; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getCounterpartyAccountNumber() { return counterpartyAccountNumber; }
    public void setCounterpartyAccountNumber(String counterpartyAccountNumber) { this.counterpartyAccountNumber = counterpartyAccountNumber; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public Date getGlPostedAt() { return glPostedAt; }
    public void setGlPostedAt(Date glPostedAt) { this.glPostedAt = glPostedAt; }
    public LocalDate getValueDate() { return valueDate; }
    public void setValueDate(LocalDate valueDate) { this.valueDate = valueDate; }
    public Long getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(Long reversalOfId) { this.reversalOfId = reversalOfId; }
    public Long getReversedById() { return reversedById; }
    public void setReversedById(Long reversedById) { this.reversedById = reversedById; }
}

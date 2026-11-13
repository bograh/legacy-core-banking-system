package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Lob;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.math.BigDecimal;
import java.util.Date;

/**
 * Four-eyes (maker-checker) approval. Added after internal audit finding IA-2021-07.
 */
@Entity
@Table(name = "APPROVAL_REQUEST")
public class ApprovalRequest {

    public static final String TYPE_LARGE_WITHDRAWAL = "LARGE_WITHDRAWAL";
    public static final String TYPE_OVERDRAFT_CHANGE = "OVERDRAFT_CHANGE";
    public static final String TYPE_LOAN = "LOAN";
    public static final String TYPE_REVERSAL = "REVERSAL";
    public static final String TYPE_ACCOUNT_UNFREEZE = "ACCOUNT_UNFREEZE";
    public static final String TYPE_ACCOUNT_CLOSURE = "ACCOUNT_CLOSURE";
    public static final String TYPE_HOLD_RELEASE = "HOLD_RELEASE";
    public static final String TYPE_KYC_VERIFICATION = "KYC_VERIFICATION";
    public static final String TYPE_LARGE_PAYMENT = "LARGE_PAYMENT";
    public static final String TYPE_CARD_LIMIT = "CARD_LIMIT";
    public static final String TYPE_TD_BREAK = "TD_BREAK";
    public static final String TYPE_REACTIVATION = "REACTIVATION";
    public static final String TYPE_BULK_PAYMENT = "BULK_PAYMENT";
    public static final String TYPE_SAR_FILING = "SAR_FILING";

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 20, nullable = false)
    private String requestType;

    @Column(length = 20)
    private String accountNumber;

    @Column(precision = 19, scale = 2)
    private BigDecimal amount;

    /** JSON payload replayed on approval */
    @Lob
    private String payload;

    @Column(length = 200)
    private String summary;

    @Column(length = 50, nullable = false)
    private String makerUsername;

    @Column(length = 50)
    private String checkerUsername;

    @Column(length = 10)
    private String status = PENDING;

    @Column(length = 200)
    private String decisionComment;

    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date decidedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRequestType() { return requestType; }
    public void setRequestType(String requestType) { this.requestType = requestType; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getMakerUsername() { return makerUsername; }
    public void setMakerUsername(String makerUsername) { this.makerUsername = makerUsername; }
    public String getCheckerUsername() { return checkerUsername; }
    public void setCheckerUsername(String checkerUsername) { this.checkerUsername = checkerUsername; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDecisionComment() { return decisionComment; }
    public void setDecisionComment(String decisionComment) { this.decisionComment = decisionComment; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public Date getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Date decidedAt) { this.decidedAt = decidedAt; }
}

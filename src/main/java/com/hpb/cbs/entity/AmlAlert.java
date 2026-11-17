package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "AML_ALERT")
public class AmlAlert {

    public static final String RULE_LARGE_CASH = "LARGE_CASH";
    public static final String RULE_STRUCTURING = "STRUCTURING";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 20)
    private String accountNumber;

    @Column(length = 20, nullable = false)
    private String rule;

    @Column(precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(length = 500)
    private String details;

    /** OPEN / CLEARED / ESCALATED */
    @Column(length = 10)
    private String status = "OPEN";

    @Column(length = 50)
    private String reviewedBy;

    private LocalDateTime createdAt;

    private LocalDateTime reviewedAt;

    /** case the alert was escalated to (CBS-2515) */
    private Long caseId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getRule() { return rule; }
    public void setRule(String rule) { this.rule = rule; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }
}

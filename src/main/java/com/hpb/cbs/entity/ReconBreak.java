package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A difference found by the daily reconciliation. Stays OPEN until Finance resolves it with a note.
 *
 * @author salvarez
 * @since 4.8.0 (CBS-2430)
 */
@Entity
@Table(name = "RECON_BREAK", indexes = {@Index(name = "IDX_RECON_BREAK_DATE", columnList = "BUSINESS_DATE")})
public class ReconBreak {

    public static final String OPEN = "OPEN";
    public static final String RESOLVED = "RESOLVED";

    public static final String LEDGER_BALANCE = "LEDGER_BALANCE";
    public static final String GL_MOVEMENT = "GL_MOVEMENT";
    public static final String UNPOSTED = "UNPOSTED";
    public static final String CARD_AUTH_AGED = "CARD_AUTH_AGED";
    public static final String TILL = "TILL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long runId;

    @Column(name = "BUSINESS_DATE", nullable = false)
    private LocalDate businessDate;

    @Column(length = 20, nullable = false)
    private String checkType;

    /** account number, card auth, till code... depending on the check */
    @Column(length = 40)
    private String itemRef;

    @Column(precision = 19, scale = 2)
    private BigDecimal expected;

    @Column(precision = 19, scale = 2)
    private BigDecimal actual;

    @Column(precision = 19, scale = 2)
    private BigDecimal difference;

    @Column(length = 200)
    private String details;

    @Column(length = 10)
    private String status = OPEN;

    private LocalDateTime createdAt;

    @Column(length = 50)
    private String resolvedBy;

    private LocalDateTime resolvedAt;

    @Column(length = 200)
    private String resolutionNote;

    public ReconBreak() {
    }

    public ReconBreak(LocalDate businessDate, String checkType, String itemRef, BigDecimal expected, BigDecimal actual,
                      String details) {
        this.businessDate = businessDate;
        this.checkType = checkType;
        this.itemRef = itemRef;
        this.expected = expected;
        this.actual = actual;
        this.difference = expected == null || actual == null ? null : actual.subtract(expected);
        this.details = details != null && details.length() > 200 ? details.substring(0, 200) : details;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getRunId() { return runId; }
    public void setRunId(Long runId) { this.runId = runId; }
    public LocalDate getBusinessDate() { return businessDate; }
    public void setBusinessDate(LocalDate businessDate) { this.businessDate = businessDate; }
    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }
    public String getItemRef() { return itemRef; }
    public void setItemRef(String itemRef) { this.itemRef = itemRef; }
    public BigDecimal getExpected() { return expected; }
    public void setExpected(BigDecimal expected) { this.expected = expected; }
    public BigDecimal getActual() { return actual; }
    public void setActual(BigDecimal actual) { this.actual = actual; }
    public BigDecimal getDifference() { return difference; }
    public void setDifference(BigDecimal difference) { this.difference = difference; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getResolutionNote() { return resolutionNote; }
    public void setResolutionNote(String resolutionNote) { this.resolutionNote = resolutionNote; }
}

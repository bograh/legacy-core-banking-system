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
 * A teller's cash drawer for one business day. Replaces the paper till sheet (CBS-2398).
 *
 * expected = opening + cash in - cash out + from vault - to vault; at close the teller counts the
 * drawer and the difference (declared - expected) is the variance.
 *
 * @author rkumar
 * @since 4.8.0 (CBS-2398)
 */
@Entity
@Table(name = "TELLER_TILL", indexes = {@Index(name = "IDX_TILL_DATE", columnList = "BUSINESS_DATE")})
public class TellerTill {

    public static final String OPEN = "OPEN";
    public static final String CLOSED = "CLOSED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** branch-drawer, e.g. 101-T03 */
    @Column(length = 12, nullable = false)
    private String tillCode;

    @Column(length = 3)
    private String branchCode;

    @Column(length = 50, nullable = false)
    private String tellerUsername;

    @Column(name = "BUSINESS_DATE", nullable = false)
    private LocalDate businessDate;

    @Column(length = 10)
    private String status = OPEN;

    @Column(precision = 19, scale = 2)
    private BigDecimal openingCash = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal cashIn = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal cashOut = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal vaultIn = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal vaultOut = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal declaredCash;

    @Column(precision = 19, scale = 2)
    private BigDecimal variance;

    private LocalDateTime openedAt;

    private LocalDateTime closedAt;

    @Column(length = 50)
    private String closedBy;

    public BigDecimal getExpectedCash() {
        return openingCash.add(cashIn).subtract(cashOut).add(vaultIn).subtract(vaultOut);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTillCode() { return tillCode; }
    public void setTillCode(String tillCode) { this.tillCode = tillCode; }
    public String getBranchCode() { return branchCode; }
    public void setBranchCode(String branchCode) { this.branchCode = branchCode; }
    public String getTellerUsername() { return tellerUsername; }
    public void setTellerUsername(String tellerUsername) { this.tellerUsername = tellerUsername; }
    public LocalDate getBusinessDate() { return businessDate; }
    public void setBusinessDate(LocalDate businessDate) { this.businessDate = businessDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public BigDecimal getOpeningCash() { return openingCash; }
    public void setOpeningCash(BigDecimal openingCash) { this.openingCash = openingCash; }
    public BigDecimal getCashIn() { return cashIn; }
    public void setCashIn(BigDecimal cashIn) { this.cashIn = cashIn; }
    public BigDecimal getCashOut() { return cashOut; }
    public void setCashOut(BigDecimal cashOut) { this.cashOut = cashOut; }
    public BigDecimal getVaultIn() { return vaultIn; }
    public void setVaultIn(BigDecimal vaultIn) { this.vaultIn = vaultIn; }
    public BigDecimal getVaultOut() { return vaultOut; }
    public void setVaultOut(BigDecimal vaultOut) { this.vaultOut = vaultOut; }
    public BigDecimal getDeclaredCash() { return declaredCash; }
    public void setDeclaredCash(BigDecimal declaredCash) { this.declaredCash = declaredCash; }
    public BigDecimal getVariance() { return variance; }
    public void setVariance(BigDecimal variance) { this.variance = variance; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public void setOpenedAt(LocalDateTime openedAt) { this.openedAt = openedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
}

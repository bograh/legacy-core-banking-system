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
 * A cheque paid in at a branch (CBS-2506). The account is credited straight away; the amount stays
 * on hold until the cheque clears.
 */
@Entity
@Table(name = "CHEQUE_DEPOSIT")
public class ChequeDeposit {

    public static final String DEPOSITED = "DEPOSITED";
    public static final String CLEARED = "CLEARED";
    public static final String RETURNED = "RETURNED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 20, unique = true, nullable = false)
    private String chequeRef;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ACCOUNT_ID", nullable = false)
    private Account account;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    /** routing number of the bank the cheque is drawn on */
    @Column(length = 9, nullable = false)
    private String drawerBankCode;

    @Column(length = 34, nullable = false)
    private String drawerAccount;

    @Column(length = 10)
    private String chequeNumber;

    @Column(length = 10)
    private String status = DEPOSITED;

    @Temporal(TemporalType.TIMESTAMP)
    private Date depositedAt;

    @Column(length = 50)
    private String depositedBy;

    /** funds are released on this day */
    private LocalDate clearDate;

    private Long holdId;

    @Temporal(TemporalType.TIMESTAMP)
    private Date clearedAt;

    @Temporal(TemporalType.TIMESTAMP)
    private Date returnedAt;

    @Column(length = 100)
    private String returnReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getChequeRef() { return chequeRef; }
    public void setChequeRef(String chequeRef) { this.chequeRef = chequeRef; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getDrawerBankCode() { return drawerBankCode; }
    public void setDrawerBankCode(String drawerBankCode) { this.drawerBankCode = drawerBankCode; }
    public String getDrawerAccount() { return drawerAccount; }
    public void setDrawerAccount(String drawerAccount) { this.drawerAccount = drawerAccount; }
    public String getChequeNumber() { return chequeNumber; }
    public void setChequeNumber(String chequeNumber) { this.chequeNumber = chequeNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Date getDepositedAt() { return depositedAt; }
    public void setDepositedAt(Date depositedAt) { this.depositedAt = depositedAt; }
    public String getDepositedBy() { return depositedBy; }
    public void setDepositedBy(String depositedBy) { this.depositedBy = depositedBy; }
    public LocalDate getClearDate() { return clearDate; }
    public void setClearDate(LocalDate clearDate) { this.clearDate = clearDate; }
    public Long getHoldId() { return holdId; }
    public void setHoldId(Long holdId) { this.holdId = holdId; }
    public Date getClearedAt() { return clearedAt; }
    public void setClearedAt(Date clearedAt) { this.clearedAt = clearedAt; }
    public Date getReturnedAt() { return returnedAt; }
    public void setReturnedAt(Date returnedAt) { this.returnedAt = returnedAt; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
}

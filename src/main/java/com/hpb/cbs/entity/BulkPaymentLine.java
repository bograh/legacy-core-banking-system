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
import java.math.BigDecimal;

@Entity
@Table(name = "BULK_LINE")
public class BulkPaymentLine {

    public static final String PENDING = "PENDING";
    public static final String PAID = "PAID";
    public static final String FAILED = "FAILED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "BATCH_ID", nullable = false)
    private BulkPaymentBatch batch;

    private int lineNo;

    @Column(length = 9, nullable = false)
    private String bankCode;

    @Column(length = 34, nullable = false)
    private String accountNumber;

    @Column(length = 100)
    private String accountName;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(length = 140)
    private String reference;

    @Column(length = 10)
    private String status = PENDING;

    /** external payment or internal transfer reference once paid */
    @Column(length = 40)
    private String paymentRef;

    @Column(length = 200)
    private String error;

    public boolean isInternal() {
        return com.hpb.cbs.service.PaymentService.HPB_ROUTING.equals(bankCode);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public BulkPaymentBatch getBatch() { return batch; }
    public void setBatch(BulkPaymentBatch batch) { this.batch = batch; }
    public int getLineNo() { return lineNo; }
    public void setLineNo(int lineNo) { this.lineNo = lineNo; }
    public String getBankCode() { return bankCode; }
    public void setBankCode(String bankCode) { this.bankCode = bankCode; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; }
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
}

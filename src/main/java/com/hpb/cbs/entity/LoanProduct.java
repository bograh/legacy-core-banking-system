package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "LOAN_PRODUCT")
public class LoanProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 10, nullable = false)
    private String code;

    @Column(length = 100)
    private String name;

    /** annual nominal rate, e.g. 0.1250 */
    @Column(precision = 7, scale = 4)
    private BigDecimal annualRate;

    @Column(precision = 19, scale = 2)
    private BigDecimal maxAmount;

    private int maxTermMonths;

    @Column(precision = 19, scale = 2)
    private BigDecimal lateFee;

    private boolean active = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getAnnualRate() { return annualRate; }
    public void setAnnualRate(BigDecimal annualRate) { this.annualRate = annualRate; }
    public BigDecimal getMaxAmount() { return maxAmount; }
    public void setMaxAmount(BigDecimal maxAmount) { this.maxAmount = maxAmount; }
    public int getMaxTermMonths() { return maxTermMonths; }
    public void setMaxTermMonths(int maxTermMonths) { this.maxTermMonths = maxTermMonths; }
    public BigDecimal getLateFee() { return lateFee; }
    public void setLateFee(BigDecimal lateFee) { this.lateFee = lateFee; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

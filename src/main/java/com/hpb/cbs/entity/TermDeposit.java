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
 * Fixed-term deposit. Funds are taken from (and paid back to) a linked current/savings account.
 *
 * @author j.okafor
 * @since 3.3 (CBS-1610)
 */
@Entity
@Table(name = "TERM_DEPOSIT")
public class TermDeposit {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_MATURED = "MATURED";
    public static final String STATUS_BROKEN = "BROKEN";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 20, nullable = false)
    private String depositNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CUSTOMER_ID", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "PAYOUT_ACCOUNT_ID", nullable = false)
    private Account payoutAccount;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal principal;

    @Column(precision = 7, scale = 4)
    private BigDecimal annualRate;

    private int termMonths;

    @Temporal(TemporalType.DATE)
    private Date startDate;

    @Temporal(TemporalType.DATE)
    private Date maturityDate;

    @Column(length = 10)
    private String status = STATUS_ACTIVE;

    private Boolean autoRenew = Boolean.FALSE;

    @Column(precision = 19, scale = 2)
    private BigDecimal interestPaid;

    @Temporal(TemporalType.DATE)
    private Date closedDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDepositNumber() { return depositNumber; }
    public void setDepositNumber(String depositNumber) { this.depositNumber = depositNumber; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public Account getPayoutAccount() { return payoutAccount; }
    public void setPayoutAccount(Account payoutAccount) { this.payoutAccount = payoutAccount; }
    public BigDecimal getPrincipal() { return principal; }
    public void setPrincipal(BigDecimal principal) { this.principal = principal; }
    public BigDecimal getAnnualRate() { return annualRate; }
    public void setAnnualRate(BigDecimal annualRate) { this.annualRate = annualRate; }
    public int getTermMonths() { return termMonths; }
    public void setTermMonths(int termMonths) { this.termMonths = termMonths; }
    public Date getStartDate() { return startDate; }
    public void setStartDate(Date startDate) { this.startDate = startDate; }
    public Date getMaturityDate() { return maturityDate; }
    public void setMaturityDate(Date maturityDate) { this.maturityDate = maturityDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getAutoRenew() { return autoRenew; }
    public void setAutoRenew(Boolean autoRenew) { this.autoRenew = autoRenew; }
    public BigDecimal getInterestPaid() { return interestPaid; }
    public void setInterestPaid(BigDecimal interestPaid) { this.interestPaid = interestPaid; }
    public Date getClosedDate() { return closedDate; }
    public void setClosedDate(Date closedDate) { this.closedDate = closedDate; }
}

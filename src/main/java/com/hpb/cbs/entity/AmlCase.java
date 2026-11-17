package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDateTime;

/**
 * AML investigation (CBS-2515). Opened from one or more alerts on an account; ends either closed
 * with no further action or with a suspicious activity report (SAR) filed after MLRO approval.
 */
@Entity
@Table(name = "AML_CASE")
public class AmlCase {

    public static final String OPEN = "OPEN";
    public static final String INVESTIGATING = "INVESTIGATING";
    public static final String SAR_PENDING = "SAR_PENDING";
    public static final String SAR_FILED = "SAR_FILED";
    public static final String CLOSED = "CLOSED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 20, unique = true, nullable = false)
    private String caseRef;

    @Column(length = 20, nullable = false)
    private String accountNumber;

    @Column(length = 100)
    private String customerName;

    @Column(length = 15)
    private String status = OPEN;

    @Column(length = 50)
    private String assignedTo;

    @Column(length = 50)
    private String openedBy;

    private LocalDateTime openedAt;

    private LocalDateTime closedAt;

    @Column(length = 200)
    private String outcome;

    @Column(length = 30)
    private String sarReference;

    public boolean isOpen() {
        return OPEN.equals(status) || INVESTIGATING.equals(status) || SAR_PENDING.equals(status);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCaseRef() { return caseRef; }
    public void setCaseRef(String caseRef) { this.caseRef = caseRef; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getOpenedBy() { return openedBy; }
    public void setOpenedBy(String openedBy) { this.openedBy = openedBy; }
    public LocalDateTime getOpenedAt() { return openedAt; }
    public void setOpenedAt(LocalDateTime openedAt) { this.openedAt = openedAt; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public String getSarReference() { return sarReference; }
    public void setSarReference(String sarReference) { this.sarReference = sarReference; }
}

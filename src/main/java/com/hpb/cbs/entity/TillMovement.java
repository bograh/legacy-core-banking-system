package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One cash movement in or out of a till.
 *
 * @author rkumar
 * @since 4.8.0 (CBS-2398)
 */
@Entity
@Table(name = "TILL_MOVEMENT", indexes = {@Index(name = "IDX_TILL_MOVEMENT_TILL", columnList = "TILL_ID")})
public class TillMovement {

    public static final String CASH_IN = "CASH_IN";
    public static final String CASH_OUT = "CASH_OUT";
    public static final String VAULT_IN = "VAULT_IN";
    public static final String VAULT_OUT = "VAULT_OUT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "TILL_ID", nullable = false)
    private Long tillId;

    @Column(length = 10, nullable = false)
    private String movementType;

    @Column(precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    /** ledger reference for customer cash, free text for vault transfers */
    @Column(length = 40)
    private String reference;

    private LocalDateTime createdAt;

    @Column(length = 50)
    private String createdBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTillId() { return tillId; }
    public void setTillId(Long tillId) { this.tillId = tillId; }
    public String getMovementType() { return movementType; }
    public void setMovementType(String movementType) { this.movementType = movementType; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}

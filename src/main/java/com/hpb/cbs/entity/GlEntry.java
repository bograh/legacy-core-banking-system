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

/**
 * One side of a double-entry journal posting.
 *
 * @author salvarez
 * @since 4.5.4 (CBS-2077)
 */
@Entity
@Table(name = "GL_ENTRY", indexes = {@Index(name = "IDX_GL_DATE", columnList = "JOURNAL_DATE")})
public class GlEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "JOURNAL_DATE", nullable = false)
    private LocalDate journalDate;

    @Column(length = 10, nullable = false)
    private String glCode;

    @Column(precision = 19, scale = 2)
    private BigDecimal debit = BigDecimal.ZERO;

    @Column(precision = 19, scale = 2)
    private BigDecimal credit = BigDecimal.ZERO;

    private Long sourceTxnId;

    @Column(length = 140)
    private String narrative;

    public GlEntry() {
    }

    public GlEntry(LocalDate journalDate, String glCode, BigDecimal debit, BigDecimal credit, Long sourceTxnId,
                   String narrative) {
        this.journalDate = journalDate;
        this.glCode = glCode;
        this.debit = debit;
        this.credit = credit;
        this.sourceTxnId = sourceTxnId;
        this.narrative = narrative;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getJournalDate() { return journalDate; }
    public void setJournalDate(LocalDate journalDate) { this.journalDate = journalDate; }
    public String getGlCode() { return glCode; }
    public void setGlCode(String glCode) { this.glCode = glCode; }
    public BigDecimal getDebit() { return debit; }
    public void setDebit(BigDecimal debit) { this.debit = debit; }
    public BigDecimal getCredit() { return credit; }
    public void setCredit(BigDecimal credit) { this.credit = credit; }
    public Long getSourceTxnId() { return sourceTxnId; }
    public void setSourceTxnId(Long sourceTxnId) { this.sourceTxnId = sourceTxnId; }
    public String getNarrative() { return narrative; }
    public void setNarrative(String narrative) { this.narrative = narrative; }
}

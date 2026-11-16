package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One execution of the daily reconciliation.
 *
 * @author salvarez
 * @since 4.8.0 (CBS-2430)
 */
@Entity
@Table(name = "RECON_RUN")
public class ReconRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate businessDate;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    private int checksRun;

    private int breaksFound;

    /** COMPLETED / FAILED */
    @Column(length = 10)
    private String status;

    @Column(length = 50)
    private String runBy;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public LocalDate getBusinessDate() { return businessDate; }
    public void setBusinessDate(LocalDate businessDate) { this.businessDate = businessDate; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public int getChecksRun() { return checksRun; }
    public void setChecksRun(int checksRun) { this.checksRun = checksRun; }
    public int getBreaksFound() { return breaksFound; }
    public void setBreaksFound(int breaksFound) { this.breaksFound = breaksFound; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRunBy() { return runBy; }
    public void setRunBy(String runBy) { this.runBy = runBy; }
}

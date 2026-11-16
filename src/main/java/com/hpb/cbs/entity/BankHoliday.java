package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDate;

/**
 * Non-business day for the bank (Federal Reserve holiday calendar). Loaded by Operations each
 * December for the following year; weekends are not stored.
 *
 * @author salvarez
 * @since 4.8.0 (CBS-2410)
 */
@Entity
@Table(name = "BANK_HOLIDAY")
public class BankHoliday {

    @Id
    @Column(name = "HOLIDAY_DATE")
    private LocalDate holidayDate;

    @Column(length = 60, nullable = false)
    private String name;

    public BankHoliday() {
    }

    public BankHoliday(LocalDate holidayDate, String name) {
        this.holidayDate = holidayDate;
        this.name = name;
    }

    public LocalDate getHolidayDate() { return holidayDate; }
    public void setHolidayDate(LocalDate holidayDate) { this.holidayDate = holidayDate; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}

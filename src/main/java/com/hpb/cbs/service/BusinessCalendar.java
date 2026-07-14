package com.hpb.cbs.service;

import com.hpb.cbs.entity.BankHoliday;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.repository.BankHolidayRepository;
import com.hpb.cbs.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * Business days, cut-off times and value dates.
 *
 * Branch cash and internal entries booked after the branch cut-off, or on a weekend or holiday,
 * take the next business day as their value date. External payments use the (earlier) clearing
 * cut-off, because the ACH file for the day has to be with the operator by then.
 *
 * @author salvarez
 * @since 4.8.0 (CBS-2410)
 */
@Service
public class BusinessCalendar {

    @Autowired
    private BankHolidayRepository holidayRepository;

    @Autowired
    private AuditService auditService;

    @Value("${cbs.bank.zone:America/New_York}")
    private String bankZone;

    @Value("${cbs.cutoff.branch:17:00}")
    private String branchCutoff;

    @Value("${cbs.cutoff.payments:15:30}")
    private String paymentsCutoff;

    public ZoneId zone() {
        return ZoneId.of(bankZone);
    }

    public LocalDate today() {
        return LocalDate.now(zone());
    }

    public boolean isWeekend(LocalDate date) {
        DayOfWeek d = date.getDayOfWeek();
        return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY;
    }

    public boolean isHoliday(LocalDate date) {
        return holidayRepository.existsById(date);
    }

    public boolean isBusinessDay(LocalDate date) {
        return !isWeekend(date) && !isHoliday(date);
    }

    /**
     * @return the first business day after the given date
     */
    public LocalDate nextBusinessDay(LocalDate date) {
        LocalDate next = date.plusDays(1);
        while (isHoliday(next)) {
            next = next.plusDays(1);
        }
        if (next.getDayOfWeek() == DayOfWeek.SATURDAY) {
            next = next.plusDays(2);
        } else if (next.getDayOfWeek() == DayOfWeek.SUNDAY) {
            next = next.plusDays(1);
        }
        return next;
    }

    /**
     * @return the given date if it is a business day, otherwise the next one
     */
    public LocalDate businessDayOnOrAfter(LocalDate date) {
        return isBusinessDay(date) ? date : nextBusinessDay(date);
    }

    /** Value date for branch and internal entries booked at the given time. */
    public LocalDate branchValueDate(Date bookedAt) {
        return valueDate(bookedAt, LocalTime.parse(branchCutoff));
    }

    /** Value (settlement) date for an outgoing external payment submitted at the given time. */
    public LocalDate paymentValueDate(Date submittedAt) {
        return valueDate(submittedAt, LocalTime.parse(paymentsCutoff));
    }

    private LocalDate valueDate(Date when, LocalTime cutoff) {
        LocalDateTime local = LocalDateTime.ofInstant(when.toInstant(), zone());
        LocalDate day = local.toLocalDate();
        if (!isBusinessDay(day) || !local.toLocalTime().isBefore(cutoff)) {
            return nextBusinessDay(day);
        }
        return day;
    }

    public List<BankHoliday> holidays(int year) {
        return holidayRepository.findByHolidayDateBetweenOrderByHolidayDate(
                LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    @Transactional
    public BankHoliday addHoliday(LocalDate date, String name) {
        if (date == null || name == null || name.trim().isEmpty()) {
            throw new BankingException("Date and name are required");
        }
        if (isWeekend(date)) {
            throw new BankingException(date + " is a weekend");
        }
        BankHoliday h = holidayRepository.save(new BankHoliday(date, name.trim()));
        auditService.log("HOLIDAY_ADDED", "CALENDAR", null, date + " " + name + " by " + SecurityUtils.currentUsername());
        return h;
    }
}

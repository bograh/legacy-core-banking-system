package com.hpb.cbs.repository;

import com.hpb.cbs.entity.BankHoliday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BankHolidayRepository extends JpaRepository<BankHoliday, LocalDate> {

    List<BankHoliday> findByHolidayDateBetweenOrderByHolidayDate(LocalDate from, LocalDate to);
}

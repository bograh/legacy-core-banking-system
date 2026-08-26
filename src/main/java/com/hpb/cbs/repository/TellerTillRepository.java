package com.hpb.cbs.repository;

import com.hpb.cbs.entity.TellerTill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface TellerTillRepository extends JpaRepository<TellerTill, Long> {

    TellerTill findFirstByTellerUsernameAndStatus(String tellerUsername, String status);

    boolean existsByTillCodeAndBusinessDate(String tillCode, LocalDate businessDate);

    List<TellerTill> findByBusinessDateOrderByTillCode(LocalDate businessDate);

    List<TellerTill> findByStatusAndBusinessDateBefore(String status, LocalDate businessDate);
}

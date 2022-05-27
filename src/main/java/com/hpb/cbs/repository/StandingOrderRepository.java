package com.hpb.cbs.repository;

import com.hpb.cbs.entity.StandingOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface StandingOrderRepository extends JpaRepository<StandingOrder, Long> {

    List<StandingOrder> findByStatusAndNextRunDateLessThanEqual(String status, LocalDate date);

    List<StandingOrder> findByFromAccountCustomerUsername(String username);
}

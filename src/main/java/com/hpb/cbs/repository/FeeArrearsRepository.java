package com.hpb.cbs.repository;

import com.hpb.cbs.entity.FeeArrears;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeeArrearsRepository extends JpaRepository<FeeArrears, Long> {

    List<FeeArrears> findByStatusOrderByCreatedAtAsc(String status);

    List<FeeArrears> findByAccountIdOrderByCreatedAtDesc(Long accountId);
}

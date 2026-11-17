package com.hpb.cbs.repository;

import com.hpb.cbs.entity.AmlAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AmlAlertRepository extends JpaRepository<AmlAlert, Long> {

    List<AmlAlert> findByStatusOrderByCreatedAtDesc(String status);

    List<AmlAlert> findTop100ByOrderByCreatedAtDesc();

    List<AmlAlert> findByCaseIdOrderByCreatedAtAsc(Long caseId);
}

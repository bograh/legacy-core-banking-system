package com.hpb.cbs.repository;

import com.hpb.cbs.entity.InterestRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InterestRunRepository extends JpaRepository<InterestRun, Long> {

    List<InterestRun> findByPeriod(String period);

    List<InterestRun> findTop12ByOrderByStartedAtDesc();
}

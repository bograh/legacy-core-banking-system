package com.hpb.cbs.repository;

import com.hpb.cbs.entity.EodRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EodRunRepository extends JpaRepository<EodRun, Long> {

    List<EodRun> findTop30ByOrderByStartedAtDesc();
}

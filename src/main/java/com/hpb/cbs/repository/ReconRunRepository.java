package com.hpb.cbs.repository;

import com.hpb.cbs.entity.ReconRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReconRunRepository extends JpaRepository<ReconRun, Long> {

    List<ReconRun> findTop30ByOrderByStartedAtDesc();
}

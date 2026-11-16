package com.hpb.cbs.repository;

import com.hpb.cbs.entity.TillMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TillMovementRepository extends JpaRepository<TillMovement, Long> {

    List<TillMovement> findByTillIdOrderByCreatedAtAsc(Long tillId);
}

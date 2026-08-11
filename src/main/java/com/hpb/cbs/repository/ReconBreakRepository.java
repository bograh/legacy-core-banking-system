package com.hpb.cbs.repository;

import com.hpb.cbs.entity.ReconBreak;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ReconBreakRepository extends JpaRepository<ReconBreak, Long> {

    List<ReconBreak> findTop200ByStatusOrderByBusinessDateDescIdAsc(String status);

    List<ReconBreak> findByBusinessDateOrderByCheckTypeAscIdAsc(LocalDate businessDate);

    long countByStatus(String status);

    @Modifying
    @Query("delete from ReconBreak b where b.businessDate = :date and b.status = 'OPEN'")
    int deleteOpenForDate(@Param("date") LocalDate date);
}

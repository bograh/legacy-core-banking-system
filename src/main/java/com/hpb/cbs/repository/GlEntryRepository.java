package com.hpb.cbs.repository;

import com.hpb.cbs.entity.GlEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface GlEntryRepository extends JpaRepository<GlEntry, Long> {

    /** rows of [glCode, sum(debit), sum(credit)] */
    @Query("select e.glCode, sum(e.debit), sum(e.credit) from GlEntry e where e.journalDate <= :asOf "
            + "group by e.glCode order by e.glCode")
    List<Object[]> trialBalance(@Param("asOf") LocalDate asOf);

    @Query("select e.glCode, sum(e.debit), sum(e.credit) from GlEntry e where e.journalDate = :date "
            + "group by e.glCode order by e.glCode")
    List<Object[]> movementsForDate(@Param("date") LocalDate date);
}

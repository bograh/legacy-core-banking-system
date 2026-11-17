package com.hpb.cbs.repository;

import com.hpb.cbs.entity.AmlCase;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AmlCaseRepository extends JpaRepository<AmlCase, Long> {

    AmlCase findByCaseRef(String caseRef);

    List<AmlCase> findByAccountNumberAndStatusIn(String accountNumber, List<String> statuses);

    List<AmlCase> findTop200ByOrderByOpenedAtDesc();
}

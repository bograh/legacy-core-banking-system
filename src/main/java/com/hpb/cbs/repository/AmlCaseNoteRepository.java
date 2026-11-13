package com.hpb.cbs.repository;

import com.hpb.cbs.entity.AmlCaseNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AmlCaseNoteRepository extends JpaRepository<AmlCaseNote, Long> {

    List<AmlCaseNote> findByCaseIdOrderByCreatedAtAsc(Long caseId);
}

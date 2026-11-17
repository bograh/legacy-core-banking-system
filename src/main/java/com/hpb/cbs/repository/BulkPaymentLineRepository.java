package com.hpb.cbs.repository;

import com.hpb.cbs.entity.BulkPaymentLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BulkPaymentLineRepository extends JpaRepository<BulkPaymentLine, Long> {

    List<BulkPaymentLine> findByBatchIdOrderByLineNoAsc(Long batchId);
}

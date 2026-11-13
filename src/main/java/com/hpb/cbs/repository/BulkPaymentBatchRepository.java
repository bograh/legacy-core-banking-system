package com.hpb.cbs.repository;

import com.hpb.cbs.entity.BulkPaymentBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BulkPaymentBatchRepository extends JpaRepository<BulkPaymentBatch, Long> {

    BulkPaymentBatch findByBatchRef(String batchRef);

    List<BulkPaymentBatch> findByStatusOrderByCreatedAtAsc(String status);

    List<BulkPaymentBatch> findByAccountCustomerUsernameOrderByCreatedAtDesc(String username);

    List<BulkPaymentBatch> findTop100ByOrderByCreatedAtDesc();
}

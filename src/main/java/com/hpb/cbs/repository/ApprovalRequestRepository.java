package com.hpb.cbs.repository;

import com.hpb.cbs.entity.ApprovalRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, Long> {

    List<ApprovalRequest> findByStatusOrderByCreatedAtAsc(String status);

    List<ApprovalRequest> findTop50ByOrderByCreatedAtDesc();

    List<ApprovalRequest> findByAccountNumberAndStatusOrderByCreatedAtAsc(String accountNumber, String status);
}

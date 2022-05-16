package com.hpb.cbs.repository;

import com.hpb.cbs.entity.ExternalPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Date;
import java.util.List;

public interface ExternalPaymentRepository extends JpaRepository<ExternalPayment, Long> {

    ExternalPayment findByPaymentRef(String paymentRef);

    ExternalPayment findFirstByRequestIdAndStatus(String requestId, String status);

    List<ExternalPayment> findByStatus(String status);

    List<ExternalPayment> findByStatusAndSentAtBefore(String status, Date before);

    List<ExternalPayment> findByFromAccountCustomerUsernameOrderByCreatedAtDesc(String username);

    List<ExternalPayment> findTop100ByOrderByCreatedAtDesc();
}

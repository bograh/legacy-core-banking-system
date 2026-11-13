package com.hpb.cbs.repository;

import com.hpb.cbs.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findTop100ByCustomerIdOrderByCreatedAtDesc(Long customerId);

    long countByCustomerIdAndReadAtIsNull(Long customerId);
}

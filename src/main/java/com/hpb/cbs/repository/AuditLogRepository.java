package com.hpb.cbs.repository;

import com.hpb.cbs.entity.AuditLog;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface AuditLogRepository extends CrudRepository<AuditLog, Long> {

    List<AuditLog> findTop100ByOrderByTimestampDesc();

    List<AuditLog> findByEntityTypeAndEntityIdOrderByTimestampDesc(String entityType, Long entityId);

    List<AuditLog> findByUsernameOrderByTimestampDesc(String username);

    List<AuditLog> findTop1000ByIdGreaterThanAndActionInOrderByIdAsc(Long id, List<String> actions);

    AuditLog findTopByOrderByIdDesc();
}

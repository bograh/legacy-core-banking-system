package com.hpb.cbs.service;

import com.hpb.cbs.entity.AuditLog;
import com.hpb.cbs.repository.AuditLogRepository;
import com.hpb.cbs.utils.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditService {

    private static final Logger LOG = LoggerFactory.getLogger(AuditService.class);

    @Autowired
    private AuditLogRepository auditLogRepository;

    /**
     * Audit entries are written in their own transaction so they survive a rollback of the caller.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String action, String entityType, Long entityId, String details) {
        try {
            String user = SecurityUtils.currentUsername();
            if (details != null && details.length() > 1000) {
                details = details.substring(0, 1000);
            }
            auditLogRepository.save(new AuditLog(action, entityType, entityId, user, details));
        } catch (Exception e) {
            // never let auditing break a business transaction
            LOG.error("Failed to write audit entry " + action, e);
        }
    }

    public List<AuditLog> recent() {
        return auditLogRepository.findTop100ByOrderByTimestampDesc();
    }

    public List<AuditLog> forEntity(String entityType, Long entityId) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByTimestampDesc(entityType, entityId);
    }
}

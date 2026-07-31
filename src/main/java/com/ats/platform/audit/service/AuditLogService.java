package com.ats.platform.audit.service;

import com.ats.platform.audit.entity.AuditAction;
import com.ats.platform.audit.entity.AuditLog;
import com.ats.platform.audit.repository.AuditLogRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogRepository;

    /**
     * Runs in the caller's transaction (default propagation): if the action being
     * audited rolls back, its audit entry should roll back with it. Any failure
     * writing the entry itself is logged and swallowed, never propagated, so
     * audit logging can never break the primary action.
     */
    @Transactional
    public void record(UUID actorUserId, String actorEmail, AuditAction action, String targetType, UUID targetId, String details) {
        try {
            AuditLog entry = new AuditLog();
            entry.setActorUserId(actorUserId);
            entry.setActorEmail(actorEmail);
            entry.setAction(action);
            entry.setTargetType(targetType);
            entry.setTargetId(targetId);
            entry.setDetails(details);
            auditLogRepository.save(entry);
        } catch (Exception e) {
            log.warn("Failed to write audit log entry for action {}: {}", action, e.getMessage());
        }
    }
}

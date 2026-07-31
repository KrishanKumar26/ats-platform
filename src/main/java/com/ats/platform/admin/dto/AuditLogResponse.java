package com.ats.platform.admin.dto;

import com.ats.platform.audit.entity.AuditAction;
import com.ats.platform.audit.entity.AuditLog;
import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID actorUserId,
        String actorEmail,
        AuditAction action,
        String targetType,
        UUID targetId,
        String details,
        Instant createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(), log.getActorUserId(), log.getActorEmail(), log.getAction(),
                log.getTargetType(), log.getTargetId(), log.getDetails(), log.getCreatedAt());
    }
}

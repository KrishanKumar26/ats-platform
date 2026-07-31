package com.ats.platform.audit.entity;

import com.ats.platform.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

/**
 * Deliberately not JPA-relation-mapped to actors/targets: an audit entry must
 * remain writable and readable even if the referenced user/entity is later
 * deleted, and must never fail to persist because of a lazy-loading issue.
 * Never store credentials or secrets in {@code details} — see PRD security NFRs.
 */
@Getter
@Setter
@Entity
@Table(name = "audit_logs")
public class AuditLog extends BaseEntity {

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_email")
    private String actorEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private AuditAction action;

    @Column(name = "target_type", length = 50)
    private String targetType;

    @Column(name = "target_id")
    private UUID targetId;

    @Column(length = 1000)
    private String details;
}

package com.nextapply.admin.dto;

import com.nextapply.admin.entity.AdminAuditLog;
import com.nextapply.admin.enums.AdminAuditActionType;
import com.nextapply.admin.enums.AdminTargetType;
import java.time.Instant;
import java.util.UUID;

public record AdminAuditLogResponse(
        UUID id,
        UUID adminUserId,
        String adminEmail,
        AdminAuditActionType actionType,
        AdminTargetType targetType,
        UUID targetId,
        String metadataJson,
        Instant createdAt
) {

    public static AdminAuditLogResponse from(AdminAuditLog log) {
        return new AdminAuditLogResponse(
                log.getId(),
                log.getAdminUser() == null ? null : log.getAdminUser().getId(),
                log.getAdminUser() == null ? null : log.getAdminUser().getEmail(),
                log.getActionType(),
                log.getTargetType(),
                log.getTargetId(),
                log.getMetadataJson(),
                log.getCreatedAt()
        );
    }
}

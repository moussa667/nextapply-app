package com.nextapply.admin.dto;

import com.nextapply.admin.entity.AdminEmailLog;
import com.nextapply.admin.enums.AdminEmailLogStatus;
import com.nextapply.admin.enums.AdminEmailTargetType;
import java.time.Instant;
import java.util.UUID;

public record AdminRecentEmailLogResponse(
        UUID id,
        UUID sentByUserId,
        String sentByEmail,
        AdminEmailTargetType targetType,
        UUID targetUserId,
        String recipientEmail,
        String segmentName,
        String subject,
        AdminEmailLogStatus status,
        Instant sentAt
) {

    public static AdminRecentEmailLogResponse from(AdminEmailLog log) {
        return new AdminRecentEmailLogResponse(
                log.getId(),
                log.getSentByUser() == null ? null : log.getSentByUser().getId(),
                log.getSentByUser() == null ? null : log.getSentByUser().getEmail(),
                log.getTargetType(),
                log.getTargetUser() == null ? null : log.getTargetUser().getId(),
                log.getRecipientEmail(),
                log.getSegmentName(),
                log.getSubject(),
                log.getStatus(),
                log.getSentAt()
        );
    }
}

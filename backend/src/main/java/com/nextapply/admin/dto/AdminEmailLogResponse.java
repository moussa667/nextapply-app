package com.nextapply.admin.dto;

import com.nextapply.admin.entity.AdminEmailLog;
import com.nextapply.admin.enums.AdminEmailLogStatus;
import com.nextapply.admin.enums.AdminEmailTargetType;
import java.time.Instant;
import java.util.UUID;

public record AdminEmailLogResponse(
        UUID id,
        UUID sentByUserId,
        String sentByEmail,
        AdminEmailTargetType targetType,
        UUID targetUserId,
        String recipientEmail,
        String segmentName,
        String subject,
        String body,
        AdminEmailLogStatus status,
        String failureReason,
        Instant sentAt
) {

    public static AdminEmailLogResponse from(AdminEmailLog log) {
        return new AdminEmailLogResponse(
                log.getId(),
                log.getSentByUser() == null ? null : log.getSentByUser().getId(),
                log.getSentByUser() == null ? null : log.getSentByUser().getEmail(),
                log.getTargetType(),
                log.getTargetUser() == null ? null : log.getTargetUser().getId(),
                log.getRecipientEmail(),
                log.getSegmentName(),
                log.getSubject(),
                log.getBody(),
                log.getStatus(),
                log.getFailureReason(),
                log.getSentAt()
        );
    }
}

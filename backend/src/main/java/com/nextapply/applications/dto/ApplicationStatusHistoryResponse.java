package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationStatusHistory;
import com.nextapply.applications.enums.ApplicationStatus;
import java.time.Instant;
import java.util.UUID;

public record ApplicationStatusHistoryResponse(
        UUID id,
        UUID applicationId,
        ApplicationStatus previousStatus,
        ApplicationStatus newStatus,
        Instant changedAt,
        UUID changedByUserId,
        String note
) {

    public static ApplicationStatusHistoryResponse from(ApplicationStatusHistory history) {
        return new ApplicationStatusHistoryResponse(
                history.getId(),
                history.getApplication().getId(),
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getChangedAt(),
                history.getChangedByUser().getId(),
                history.getNote()
        );
    }
}

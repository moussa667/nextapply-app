package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ApplicationActionResponse(
        UUID id,
        UUID applicationId,
        ApplicationActionType actionType,
        ApplicationActionStatus status,
        LocalDate recommendedFor,
        Instant completedAt,
        Instant skippedAt,
        Instant canceledAt,
        ApplicationActionChannel channel,
        String reasoningSummary,
        UUID targetContactId,
        String targetContactName,
        Instant createdAt,
        Instant updatedAt,
        boolean isOverdue
) {

    public static ApplicationActionResponse from(ApplicationAction action, LocalDate today) {
        ApplicationContact targetContact = action.getTargetContact();
        return new ApplicationActionResponse(
                action.getId(),
                action.getApplication().getId(),
                action.getActionType(),
                action.getStatus(),
                action.getRecommendedFor(),
                action.getCompletedAt(),
                action.getSkippedAt(),
                action.getCanceledAt(),
                action.getChannel(),
                action.getReasoningSummary(),
                targetContact == null ? null : targetContact.getId(),
                targetContact == null ? null : targetContact.getFullName(),
                action.getCreatedAt(),
                action.getUpdatedAt(),
                action.getRecommendedFor() != null && action.getRecommendedFor().isBefore(today)
        );
    }
}

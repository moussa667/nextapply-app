package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.LocalDate;
import java.util.UUID;

public record ActionSummaryResponse(
        UUID id,
        UUID applicationId,
        String companyName,
        String jobTitle,
        ApplicationActionType actionType,
        ApplicationActionStatus status,
        LocalDate recommendedFor,
        ApplicationActionChannel channel,
        String reasoningSummary,
        boolean isOverdue
) {

    public static ActionSummaryResponse from(ApplicationAction action, LocalDate today) {
        return new ActionSummaryResponse(
                action.getId(),
                action.getApplication().getId(),
                action.getApplication().getCompanyName(),
                action.getApplication().getJobTitle(),
                action.getActionType(),
                action.getStatus(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getReasoningSummary(),
                action.getRecommendedFor() != null && action.getRecommendedFor().isBefore(today)
        );
    }
}

package com.nextapply.admin.dto;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AdminActionSnippetResponse(
        UUID id,
        UUID applicationId,
        String companyName,
        ApplicationActionType actionType,
        ApplicationActionStatus status,
        LocalDate recommendedFor,
        Instant updatedAt
) {

    public static AdminActionSnippetResponse from(ApplicationAction action) {
        return new AdminActionSnippetResponse(
                action.getId(),
                action.getApplication().getId(),
                action.getApplication().getCompanyName(),
                action.getActionType(),
                action.getStatus(),
                action.getRecommendedFor(),
                action.getUpdatedAt()
        );
    }
}

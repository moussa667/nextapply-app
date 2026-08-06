package com.nextapply.applications.dto;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationListFollowUpState;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.service.recommendation.ActionRecommendationCandidate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ApplicationSummaryResponse(
        UUID id,
        String companyName,
        String jobTitle,
        LocalDate applicationDate,
        LocalTime applicationTime,
        LocalDate effectiveApplicationDate,
        String channel,
        ApplicationChannel applicationChannel,
        String location,
        ApplicationCompanyType companyType,
        ApplicationStatus currentStatus,
        boolean doNotFollowUp,
        ApplicationListFollowUpState followUpState,
        LocalDate nextFollowUpDate,
        ApplicationActionType nextFollowUpActionType,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {

    public static ApplicationSummaryResponse from(
            Application application,
            ApplicationListFollowUpState followUpState,
            ActionRecommendationCandidate nextFollowUp
    ) {
        return new ApplicationSummaryResponse(
                application.getId(),
                application.getCompanyName(),
                application.getJobTitle(),
                application.getApplicationDate(),
                application.getApplicationTime(),
                application.getEffectiveApplicationDate(),
                application.getChannel(),
                application.getApplicationChannel(),
                application.getLocation(),
                ApplicationCompanyType.fromStoredValue(application.getCompanyType()),
                application.getCurrentStatus(),
                application.isDoNotFollowUp(),
                followUpState,
                nextFollowUp == null ? null : nextFollowUp.recommendedFor(),
                nextFollowUp == null ? null : nextFollowUp.actionType(),
                application.isArchived(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}

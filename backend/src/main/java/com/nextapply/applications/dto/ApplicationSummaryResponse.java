package com.nextapply.applications.dto;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ApplicationSummaryResponse(
        UUID id,
        String companyName,
        String jobTitle,
        LocalDate applicationDate,
        LocalDate effectiveApplicationDate,
        String channel,
        String location,
        ApplicationStatus currentStatus,
        boolean doNotFollowUp,
        boolean archived,
        Instant updatedAt
) {

    public static ApplicationSummaryResponse from(Application application) {
        return new ApplicationSummaryResponse(
                application.getId(),
                application.getCompanyName(),
                application.getJobTitle(),
                application.getApplicationDate(),
                application.getEffectiveApplicationDate(),
                application.getChannel(),
                application.getLocation(),
                application.getCurrentStatus(),
                application.isDoNotFollowUp(),
                application.isArchived(),
                application.getUpdatedAt()
        );
    }
}

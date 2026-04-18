package com.nextapply.applications.dto;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ApplicationDetailResponse(
        UUID id,
        String companyName,
        String jobTitle,
        LocalDate applicationDate,
        LocalDate effectiveApplicationDate,
        String channel,
        String location,
        String companyType,
        String jobUrl,
        String notes,
        ApplicationStatus currentStatus,
        boolean doNotFollowUp,
        boolean archived,
        Instant createdAt,
        Instant updatedAt
) {

    public static ApplicationDetailResponse from(Application application) {
        return new ApplicationDetailResponse(
                application.getId(),
                application.getCompanyName(),
                application.getJobTitle(),
                application.getApplicationDate(),
                application.getEffectiveApplicationDate(),
                application.getChannel(),
                application.getLocation(),
                application.getCompanyType(),
                application.getJobUrl(),
                application.getNotes(),
                application.getCurrentStatus(),
                application.isDoNotFollowUp(),
                application.isArchived(),
                application.getCreatedAt(),
                application.getUpdatedAt()
        );
    }
}

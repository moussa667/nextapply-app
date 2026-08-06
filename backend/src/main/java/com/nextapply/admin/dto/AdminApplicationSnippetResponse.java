package com.nextapply.admin.dto;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AdminApplicationSnippetResponse(
        UUID id,
        String companyName,
        String jobTitle,
        ApplicationStatus currentStatus,
        boolean archived,
        LocalDate applicationDate,
        Instant updatedAt
) {

    public static AdminApplicationSnippetResponse from(Application application) {
        return new AdminApplicationSnippetResponse(
                application.getId(),
                application.getCompanyName(),
                application.getJobTitle(),
                application.getCurrentStatus(),
                application.isArchived(),
                application.getApplicationDate(),
                application.getUpdatedAt()
        );
    }
}

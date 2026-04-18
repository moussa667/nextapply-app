package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateApplicationRequest(
        @NotBlank
        @Size(max = 150)
        String companyName,

        @NotBlank
        @Size(max = 150)
        String jobTitle,

        @NotNull
        LocalDate applicationDate,

        LocalDate effectiveApplicationDate,

        @Size(max = 100)
        String channel,

        @Size(max = 150)
        String location,

        @Size(max = 100)
        String companyType,

        @Size(max = 2048)
        String jobUrl,

        @Size(max = 5000)
        String notes,

        ApplicationStatus currentStatus,

        boolean doNotFollowUp
) {
}

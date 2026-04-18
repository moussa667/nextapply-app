package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeApplicationStatusRequest(
        @NotNull
        ApplicationStatus status,

        @Size(max = 1000)
        String note
) {
}

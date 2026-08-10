package com.nextapply.applications.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RescheduleActionRequest(
        @NotNull LocalDate targetDate
) {
}

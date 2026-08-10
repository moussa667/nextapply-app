package com.nextapply.applications.service.action;

import java.time.LocalDate;

public record PlanningWindow(
        LocalDate recommendedFrom,
        LocalDate targetDate,
        LocalDate recommendedUntil
) {
}

package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationStatus;

public record DashboardStatusCountResponse(
        ApplicationStatus status,
        long count
) {
}

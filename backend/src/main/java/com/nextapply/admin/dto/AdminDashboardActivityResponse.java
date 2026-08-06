package com.nextapply.admin.dto;

import java.time.Instant;
import java.util.List;

public record AdminDashboardActivityResponse(
        Instant generatedAt,
        int days,
        List<AdminDailyMetricPointResponse> registrations,
        List<AdminDailyMetricPointResponse> activeUsers
) {
}

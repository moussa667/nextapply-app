package com.nextapply.admin.dto;

import java.time.Instant;
import java.util.List;

public record AdminDashboardSummaryResponse(
        Instant generatedAt,
        AdminDashboardKpiResponse kpis,
        AdminCvAnalysisInsightsResponse cvAnalysis,
        List<AdminRecentUserResponse> recentRegistrations,
        List<AdminRecentUserResponse> recentVerifiedUsers,
        List<AdminRecentUserResponse> recentActiveUsers,
        List<AdminRecentEmailLogResponse> recentAdminEmails
) {
}

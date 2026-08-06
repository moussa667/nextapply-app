package com.nextapply.applications.dto;

import java.util.List;

public record DashboardSummaryResponse(
        int activeApplications,
        int archivedApplications,
        int interviewPipelineCount,
        int followUpBlockedCount,
        int todayActionsCount,
        int overdueActionsCount,
        List<DashboardStatusCountResponse> statusBreakdown,
        List<ActionSummaryResponse> priorityActions,
        List<ApplicationSummaryResponse> recentApplications
) {
}

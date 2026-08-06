package com.nextapply.admin.dto;

public record AdminUserUsageStatsResponse(
        long applicationCount,
        long contactCount,
        long actionCount,
        long pendingActionCount,
        long doneActionCount,
        long skippedActionCount,
        long canceledActionCount
) {
}

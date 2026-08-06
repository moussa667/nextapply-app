package com.nextapply.admin.dto;

public record AdminDashboardKpiResponse(
        long totalUsers,
        long newUsersToday,
        long newUsersThisWeek,
        long activeUsersToday,
        long activeUsersSevenDays,
        long unverifiedUsers,
        long suspendedUsers,
        long totalApplications,
        long totalActions,
        long actionsDueToday,
        long overdueActions
) {
}

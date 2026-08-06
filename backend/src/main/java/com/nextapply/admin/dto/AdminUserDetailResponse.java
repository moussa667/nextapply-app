package com.nextapply.admin.dto;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserDetailResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        UserRole role,
        boolean emailVerified,
        Instant emailVerifiedAt,
        boolean active,
        boolean suspended,
        Instant suspendedAt,
        Instant createdAt,
        Instant updatedAt,
        Instant lastLoginAt,
        Instant lastSeenAt,
        AdminUserUsageStatsResponse usage,
        List<AdminApplicationSnippetResponse> recentApplications,
        List<AdminActionSnippetResponse> recentActions
) {

    public static AdminUserDetailResponse from(
            User user,
            AdminUserUsageStatsResponse usage,
            List<AdminApplicationSnippetResponse> recentApplications,
            List<AdminActionSnippetResponse> recentActions
    ) {
        return new AdminUserDetailResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getRole(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                user.isActive(),
                user.isSuspended(),
                user.getSuspendedAt(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                user.getLastLoginAt(),
                user.getLastSeenAt(),
                usage,
                recentApplications,
                recentActions
        );
    }
}

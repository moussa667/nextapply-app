package com.nextapply.admin.dto;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.UUID;

public record AdminUserSummaryResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        UserRole role,
        boolean emailVerified,
        boolean active,
        boolean suspended,
        Instant createdAt,
        Instant lastLoginAt,
        Instant lastSeenAt,
        long applicationCount,
        long actionCount
) {

    public static AdminUserSummaryResponse from(User user, long applicationCount, long actionCount) {
        return new AdminUserSummaryResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getRole(),
                user.isEmailVerified(),
                user.isActive(),
                user.isSuspended(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                user.getLastSeenAt(),
                applicationCount,
                actionCount
        );
    }
}

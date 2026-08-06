package com.nextapply.admin.dto;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.UUID;

public record AdminRecentUserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        UserRole role,
        boolean emailVerified,
        boolean suspended,
        Instant createdAt,
        Instant emailVerifiedAt,
        Instant lastLoginAt,
        Instant lastSeenAt
) {

    public static AdminRecentUserResponse from(User user) {
        return new AdminRecentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getRole(),
                user.isEmailVerified(),
                user.isSuspended(),
                user.getCreatedAt(),
                user.getEmailVerifiedAt(),
                user.getLastLoginAt(),
                user.getLastSeenAt()
        );
    }
}

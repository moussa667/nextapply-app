package com.nextapply.auth.dto;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.UUID;

public record AuthUserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean emailVerified,
        Instant emailVerifiedAt,
        UserRole role,
        boolean suspended,
        Instant lastLoginAt,
        Instant lastSeenAt
) {

    public static AuthUserResponse from(User user) {
        return new AuthUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                user.getRole(),
                user.isSuspended(),
                user.getLastLoginAt(),
                user.getLastSeenAt()
        );
    }
}

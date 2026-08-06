package com.nextapply.users.dto;

import com.nextapply.users.entity.User;
import com.nextapply.users.enums.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CurrentUserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean emailVerified,
        Instant emailVerifiedAt,
        UserRole role,
        boolean suspended,
        Instant lastLoginAt,
        Instant lastSeenAt,
        List<String> mainSkills,
        String professionalTitle,
        String professionalSummary,
        Instant updatedAt,
        Instant createdAt
) {

    public static CurrentUserResponse from(User user) {
        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.isEmailVerified(),
                user.getEmailVerifiedAt(),
                user.getRole(),
                user.isSuspended(),
                user.getLastLoginAt(),
                user.getLastSeenAt(),
                user.getMainSkills() == null ? List.of() : List.copyOf(user.getMainSkills()),
                user.getProfessionalTitle(),
                user.getProfessionalSummary(),
                user.getUpdatedAt(),
                user.getCreatedAt()
        );
    }
}

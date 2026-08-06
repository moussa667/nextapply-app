package com.nextapply.admin.dto;

import com.nextapply.users.enums.UserRole;
import jakarta.validation.constraints.NotNull;

public record AdminChangeUserRoleRequest(
        @NotNull UserRole role
) {
}

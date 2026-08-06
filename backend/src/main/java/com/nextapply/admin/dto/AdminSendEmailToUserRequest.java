package com.nextapply.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AdminSendEmailToUserRequest(
        @NotNull UUID userId,
        @NotBlank String subject,
        @NotBlank String body
) {
}

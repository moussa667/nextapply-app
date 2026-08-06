package com.nextapply.admin.dto;

import com.nextapply.admin.enums.AdminEmailTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AdminSendEmailToSegmentRequest(
        @NotNull AdminEmailTargetType targetType,
        @NotBlank String subject,
        @NotBlank String body
) {
}

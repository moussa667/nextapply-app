package com.nextapply.admin.dto;

import com.nextapply.admin.enums.AdminEmailTargetType;

public record AdminEmailSendResponse(
        AdminEmailTargetType targetType,
        int targetedUsers,
        int sentCount,
        int failedCount
) {
}

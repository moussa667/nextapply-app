package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import java.util.UUID;

public record MessageTemplateSuggestionResponse(
        UUID id,
        String name,
        ApplicationActionType actionType,
        ApplicationActionChannel channel,
        boolean systemTemplate,
        String subject,
        String body
) {
}

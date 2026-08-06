package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import java.util.List;
import java.util.UUID;

public record SuggestedMessageTemplatesResponse(
        UUID actionId,
        ApplicationActionType actionType,
        ApplicationActionChannel channel,
        UUID targetContactId,
        String targetContactName,
        String emptyStateTitle,
        String emptyStateDescription,
        List<MessageTemplateSuggestionResponse> templates
) {
}

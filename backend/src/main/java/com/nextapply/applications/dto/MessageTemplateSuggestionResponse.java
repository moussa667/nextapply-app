package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import java.util.List;
import java.util.UUID;

public record MessageTemplateSuggestionResponse(
        UUID id,
        String name,
        ApplicationActionType actionType,
        ApplicationActionChannel channel,
        boolean systemTemplate,
        String templateKey,
        String categoryLabel,
        String description,
        MessageTemplateVariantStyle variantStyle,
        List<String> personalizationSkills,
        String usedFitStatement,
        String subject,
        String body
) {
}

package com.nextapply.applications.dto;

import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record CompleteActionRequest(
        @Size(max = 1000) String note,
        UUID messageTemplateId,
        @Size(max = 255) String messageSubject,
        @Size(max = 10000) String messageBody,
        MessageTemplateVariantStyle messageVariant,
        @Size(max = 3) List<@Size(max = 80) String> messagePersonalizationSkills,
        @Size(max = 300) String usedFitStatement
) {
}

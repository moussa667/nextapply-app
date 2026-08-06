package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ApplicationActionResponse(
        UUID id,
        UUID applicationId,
        ApplicationActionType actionType,
        ApplicationActionStatus status,
        LocalDate recommendedFor,
        Instant completedAt,
        Instant skippedAt,
        Instant canceledAt,
        ApplicationActionChannel channel,
        String reasoningSummary,
        UUID targetContactId,
        String targetContactName,
        UUID usedMessageTemplateId,
        String usedMessageTemplateNameSnapshot,
        String messageSubjectSnapshot,
        String messageBodySnapshot,
        MessageTemplateVariantStyle messageVariantSnapshot,
        List<String> messagePersonalizationSkillsSnapshot,
        String usedFitStatementSnapshot,
        Instant createdAt,
        Instant updatedAt,
        boolean isOverdue,
        boolean canceledByRule
) {

    public static ApplicationActionResponse from(ApplicationAction action, LocalDate today) {
        ApplicationContact targetContact = action.getTargetContact();
        return new ApplicationActionResponse(
                action.getId(),
                action.getApplication().getId(),
                action.getActionType(),
                action.getStatus(),
                action.getRecommendedFor(),
                action.getCompletedAt(),
                action.getSkippedAt(),
                action.getCanceledAt(),
                action.getChannel(),
                action.getReasoningSummary(),
                targetContact == null ? null : targetContact.getId(),
                targetContact == null ? null : targetContact.getFullName(),
                action.getUsedMessageTemplateId(),
                action.getUsedMessageTemplateNameSnapshot(),
                action.getMessageSubjectSnapshot(),
                action.getMessageBodySnapshot(),
                action.getMessageVariantSnapshot(),
                action.getMessagePersonalizationSkillsSnapshot() == null
                        ? List.of()
                        : List.copyOf(action.getMessagePersonalizationSkillsSnapshot()),
                action.getUsedFitStatementSnapshot(),
                action.getCreatedAt(),
                action.getUpdatedAt(),
                action.getRecommendedFor() != null && action.getRecommendedFor().isBefore(today),
                action.isCanceledByRule()
        );
    }
}

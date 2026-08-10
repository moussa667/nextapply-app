package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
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
        LocalDate recommendedFrom,
        LocalDate targetDate,
        LocalDate recommendedUntil,
        Instant completedAt,
        Instant skippedAt,
        Instant canceledAt,
        ApplicationActionChannel channel,
        String reasoningSummary,
        String reasoningCode,
        String reasoningDetails,
        String explanation,
        String schedulingPolicyVersion,
        String blockedReason,
        ApplicationActionReminderMode reminderMode,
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
        ApplicationActionTimingStatus timingStatus,
        boolean blocked,
        boolean availableNow,
        boolean canPrepareMessage,
        boolean isOverdue,
        boolean canceledByRule,
        boolean manuallyRescheduled,
        LocalDate originalTargetDate,
        Instant rescheduledAt
) {

    public static ApplicationActionResponse from(ApplicationAction action, LocalDate today) {
        ApplicationContact targetContact = action.getTargetContact();
        ApplicationActionTimingStatus timingStatus = action.resolveTimingStatus(today);
        return new ApplicationActionResponse(
                action.getId(),
                action.getApplication().getId(),
                action.getActionType(),
                action.getStatus(),
                action.getRecommendedFor(),
                action.getRecommendedFrom(),
                action.getTargetDate(),
                action.getRecommendedUntil(),
                action.getCompletedAt(),
                action.getSkippedAt(),
                action.getCanceledAt(),
                action.getChannel(),
                action.getReasoningSummary(),
                action.getReasoningCode(),
                action.getReasoningDetails(),
                action.getReasoningDetails() == null ? action.getReasoningSummary() : action.getReasoningDetails(),
                action.getSchedulingPolicyVersion(),
                action.getBlockedReason(),
                action.getReminderMode(),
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
                timingStatus,
                timingStatus == ApplicationActionTimingStatus.BLOCKED || action.getBlockedReason() != null,
                isAvailableNow(action, timingStatus),
                canPrepareMessage(action, timingStatus),
                timingStatus == ApplicationActionTimingStatus.OVERDUE,
                action.isCanceledByRule(),
                action.isManuallyRescheduled(),
                action.getOriginalTargetDate(),
                action.getRescheduledAt()
        );
    }

    private static boolean isAvailableNow(
            ApplicationAction action,
            ApplicationActionTimingStatus timingStatus
    ) {
        if (action.getStatus() != ApplicationActionStatus.PENDING) {
            return false;
        }

        return switch (timingStatus) {
            case AVAILABLE, DUE_TODAY, WITHIN_WINDOW, OVERDUE -> true;
            case UPCOMING, BLOCKED, DONE, SKIPPED, CANCELED -> false;
        };
    }

    private static boolean canPrepareMessage(
            ApplicationAction action,
            ApplicationActionTimingStatus timingStatus
    ) {
        if (action.getStatus() != ApplicationActionStatus.PENDING || timingStatus == ApplicationActionTimingStatus.BLOCKED) {
            return false;
        }

        return switch (action.getActionType()) {
            case SEND_CONNECTION_REQUEST, SEND_NUDGE, NUDGE, FOLLOW_UP_1, FOLLOW_UP_2 -> true;
            case FIND_CONTACT, CHECK_PORTAL_STATUS, NOTE -> false;
        };
    }
}

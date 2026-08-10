package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionType;

public record PlannedActionDraft(
        ApplicationActionType actionType,
        PlanningWindow window,
        ApplicationActionChannel channel,
        ApplicationActionReminderMode reminderMode,
        ApplicationContact targetContact,
        String reasoningCode,
        String reasoningSummary,
        String reasoningDetails,
        String schedulingPolicyVersion,
        String blockedReason
) {
}

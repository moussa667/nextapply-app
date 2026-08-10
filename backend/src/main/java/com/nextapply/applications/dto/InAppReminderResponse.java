package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InAppReminderResponse(
        UUID id,
        UUID actionId,
        UUID applicationId,
        ActionReminderType reminderType,
        ActionReminderChannel channel,
        ApplicationActionType actionType,
        LocalDate recommendedFor,
        String companyName,
        String jobTitle,
        Instant sentAt,
        Instant readAt,
        String title,
        String message,
        String deepLink
) {

    public static InAppReminderResponse from(ActionReminder reminder) {
        ApplicationAction action = reminder.getAction();
        String companyName = action.getApplication().getCompanyName();
        String jobTitle = action.getApplication().getJobTitle();

        return new InAppReminderResponse(
                reminder.getId(),
                action.getId(),
                action.getApplication().getId(),
                reminder.getReminderType(),
                reminder.getChannel(),
                action.getActionType(),
                action.getRecommendedFor(),
                companyName,
                jobTitle,
                reminder.getSentAt(),
                reminder.getReadAt(),
                buildTitle(reminder.getReminderType()),
                buildMessage(action, companyName, jobTitle),
                "/applications/" + action.getApplication().getId()
        );
    }

    private static String buildTitle(ActionReminderType reminderType) {
        return switch (reminderType) {
            case DAY_BEFORE -> "Action a preparer pour demain";
            case SAME_DAY -> "Action a faire aujourd'hui";
            case OVERDUE_NUDGE -> "Action en retard dans NextApply";
        };
    }

    private static String buildMessage(ApplicationAction action, String companyName, String jobTitle) {
        String actionLabel = switch (action.getActionType()) {
            case FIND_CONTACT -> "Trouver un contact";
            case SEND_CONNECTION_REQUEST -> "Demande de connexion";
            case SEND_NUDGE, NUDGE -> "Nudge";
            case CHECK_PORTAL_STATUS -> "Verification portail";
            case FOLLOW_UP_1 -> "Relance 1";
            case FOLLOW_UP_2 -> "Relance 2";
            case NOTE -> "Note";
        };

        return actionLabel + " pour " + jobTitle + " chez " + companyName + ".";
    }
}

package com.nextapply.applications.service.reminder;

import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.shared.mail.TransactionalEmailService;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

@Service
public class ActionReminderNotificationService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final String frontendBaseUrl;
    private final TransactionalEmailService transactionalEmailService;

    public ActionReminderNotificationService(
            @Value("${app.frontend.base-url:http://localhost:4200}") String frontendBaseUrl,
            TransactionalEmailService transactionalEmailService
    ) {
        this.frontendBaseUrl = stripTrailingSlash(frontendBaseUrl);
        this.transactionalEmailService = transactionalEmailService;
    }

    public void sendReminderEmail(ActionReminder reminder) {
        sendReminderEmailBatch(List.of(reminder));
    }

    public void sendReminderEmailBatch(List<ActionReminder> reminders) {
        Assert.notEmpty(reminders, "At least one reminder is required");

        ActionReminder leadReminder = reminders.getFirst();
        ApplicationAction action = leadReminder.getAction();
        String recipient = action.getApplication().getUser().getEmail();
        String subject = buildSubject(leadReminder.getReminderType(), reminders.size());
        String body = reminders.size() == 1
                ? buildSingleReminderBody(action)
                : buildDigestBody(reminders);

        transactionalEmailService.sendPlainText(recipient, subject, body);
    }

    private String buildSubject(ActionReminderType reminderType, int reminderCount) {
        if (reminderCount <= 1) {
            return buildSingleSubject(reminderType);
        }

        return switch (reminderType) {
            case DAY_BEFORE -> reminderCount + " actions a preparer demain dans NextApply";
            case SAME_DAY -> reminderCount + " actions a faire aujourd'hui dans NextApply";
            case OVERDUE_NUDGE -> reminderCount + " actions en retard dans NextApply";
        };
    }

    private String buildSingleSubject(ActionReminderType reminderType) {
        return switch (reminderType) {
            case DAY_BEFORE -> "Action a preparer demain dans NextApply";
            case SAME_DAY -> "Action a faire aujourd'hui dans NextApply";
            case OVERDUE_NUDGE -> "Action en retard dans NextApply";
        };
    }

    private String buildSingleReminderBody(ApplicationAction action) {
        String recommendedFor = formatRecommendedFor(action);

        return """
                Une action demande ton attention dans NextApply.

                Entreprise: %s
                Poste: %s
                Action: %s
                Date recommandee: %s

                Ouvrir la candidature:
                %s/applications/%s
                """.formatted(
                action.getApplication().getCompanyName(),
                action.getApplication().getJobTitle(),
                action.getActionType(),
                recommendedFor,
                frontendBaseUrl,
                action.getApplication().getId()
        );
    }

    private String buildDigestBody(List<ActionReminder> reminders) {
        String intro = """
                Plusieurs actions demandent ton attention dans NextApply.

                """;
        String actionsList = reminders.stream()
                .sorted(Comparator
                        .comparing((ActionReminder reminder) -> reminder.getAction().getRecommendedFor())
                        .thenComparing(reminder -> reminder.getAction().getApplication().getCompanyName(), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(reminder -> reminder.getAction().getApplication().getJobTitle(), String.CASE_INSENSITIVE_ORDER))
                .map(this::formatReminderLineBlock)
                .reduce((left, right) -> left + "\n\n" + right)
                .orElse("");

        return intro + actionsList;
    }

    private String formatReminderLineBlock(ActionReminder reminder) {
        ApplicationAction action = reminder.getAction();
        String recommendedFor = formatRecommendedFor(action);

        return """
                Entreprise: %s
                Poste: %s
                Action: %s
                Date recommandee: %s
                Ouvrir: %s/applications/%s
                """.formatted(
                action.getApplication().getCompanyName(),
                action.getApplication().getJobTitle(),
                action.getActionType(),
                recommendedFor,
                frontendBaseUrl,
                action.getApplication().getId()
        );
    }

    private String formatRecommendedFor(ApplicationAction action) {
        return action.getRecommendedFor() == null
                ? "a planifier"
                : DATE_FORMATTER.format(action.getRecommendedFor());
    }

    private String stripTrailingSlash(String value) {
        if (value.endsWith("/")) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }
}

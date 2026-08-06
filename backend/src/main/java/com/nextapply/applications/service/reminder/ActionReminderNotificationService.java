package com.nextapply.applications.service.reminder;

import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderType;
import java.time.format.DateTimeFormatter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ActionReminderNotificationService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private final String frontendBaseUrl;

    public ActionReminderNotificationService(
            @Value("${app.frontend.base-url:http://localhost:4200}") String frontendBaseUrl
    ) {
        this.frontendBaseUrl = stripTrailingSlash(frontendBaseUrl);
    }

    public void sendReminderEmail(ActionReminder reminder) {
        ApplicationAction action = reminder.getAction();
        String recipient = action.getApplication().getUser().getEmail();
        String subject = buildSubject(reminder);
        String body = buildBody(action);

        log.info(
                "Action reminder email to {} | subject={} | body={}",
                recipient,
                subject,
                body
        );
    }

    private String buildSubject(ActionReminder reminder) {
        return switch (reminder.getReminderType()) {
            case DAY_BEFORE -> "Action a preparer demain dans NextApply";
            case SAME_DAY -> "Action a faire aujourd'hui dans NextApply";
            case OVERDUE_NUDGE -> "Action en retard dans NextApply";
        };
    }

    private String buildBody(ApplicationAction action) {
        String recommendedFor = action.getRecommendedFor() == null
                ? "a planifier"
                : DATE_FORMATTER.format(action.getRecommendedFor());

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

    private String stripTrailingSlash(String value) {
        if (value.endsWith("/")) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }
}

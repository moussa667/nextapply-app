package com.nextapply.applications.service.template;

import com.nextapply.applications.dto.MessageTemplateSuggestionResponse;
import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class MessageTemplateSuggestionService {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final ApplicationContactRepository contactRepository;
    private final MessageTemplateRepository messageTemplateRepository;

    @Transactional(readOnly = true)
    public SuggestedMessageTemplatesResponse getSuggestedTemplates(
            User currentUser,
            UUID applicationId,
            UUID actionId
    ) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
        ApplicationAction action = actionRepository.findByIdAndApplication_User(actionId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action not found"));

        if (!action.getApplication().getId().equals(application.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Action not found for this application");
        }

        ApplicationContact resolvedContact = resolveContact(application, action);
        List<MessageTemplate> templates = resolveTemplates(currentUser, action);
        List<MessageTemplateSuggestionResponse> suggestions = templates.stream()
                .map(template -> toResponse(template, currentUser, application, resolvedContact))
                .toList();

        return new SuggestedMessageTemplatesResponse(
                action.getId(),
                action.getActionType(),
                action.getChannel(),
                resolvedContact == null ? null : resolvedContact.getId(),
                resolvedContact == null ? null : resolvedContact.getFullName(),
                suggestions
        );
    }

    private List<MessageTemplate> resolveTemplates(User currentUser, ApplicationAction action) {
        if (action.getChannel() == null) {
            return messageTemplateRepository.findVisibleByUserAndActionType(currentUser, action.getActionType());
        }

        return messageTemplateRepository.findVisibleByUserAndActionTypeAndChannel(
                currentUser,
                action.getActionType(),
                action.getChannel()
        );
    }

    private ApplicationContact resolveContact(Application application, ApplicationAction action) {
        if (action.getTargetContact() != null) {
            return action.getTargetContact();
        }

        return contactRepository.findFirstByApplicationAndPrimaryContactTrueOrderByCreatedAtAsc(application)
                .or(() -> contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application)
                        .stream()
                        .findFirst())
                .orElse(null);
    }

    private MessageTemplateSuggestionResponse toResponse(
            MessageTemplate template,
            User currentUser,
            Application application,
            ApplicationContact contact
    ) {
        Map<String, String> variables = buildVariables(currentUser, application, contact);
        return new MessageTemplateSuggestionResponse(
                template.getId(),
                template.getName(),
                template.getActionType(),
                template.getChannel(),
                template.isSystemTemplate(),
                render(template.getSubjectTemplate(), variables),
                render(template.getBodyTemplate(), variables)
        );
    }

    private Map<String, String> buildVariables(User currentUser, Application application, ApplicationContact contact) {
        String userFullName = joinWithSpace(currentUser.getFirstName(), currentUser.getLastName());
        String contactFirstName = contact == null ? "" : extractFirstName(contact.getFullName());
        String contactGreeting = contactFirstName.isBlank() ? "Bonjour" : "Bonjour " + contactFirstName;
        String contactRole = contact == null || contact.getRoleOrTitle() == null ? "" : contact.getRoleOrTitle();

        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("companyName", defaultString(application.getCompanyName()));
        variables.put("jobTitle", defaultString(application.getJobTitle()));
        variables.put("applicationDate", formatDate(application.getApplicationDate()));
        variables.put("todayDate", formatDate(LocalDate.now()));
        variables.put("userFirstName", defaultString(currentUser.getFirstName()));
        variables.put("userLastName", defaultString(currentUser.getLastName()));
        variables.put("userFullName", userFullName);
        variables.put("contactFirstName", contactFirstName);
        variables.put("contactFullName", contact == null ? "" : defaultString(contact.getFullName()));
        variables.put("contactRoleOrTitle", contactRole);
        variables.put("contactGreeting", contactGreeting);
        return variables;
    }

    private String render(String template, Map<String, String> variables) {
        if (template == null || template.isBlank()) {
            return null;
        }

        String rendered = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }

        return rendered.trim();
    }

    private String formatDate(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMATTER.withLocale(Locale.FRANCE));
    }

    private String extractFirstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }

        return fullName.trim().split("\\s+")[0];
    }

    private String joinWithSpace(String firstName, String lastName) {
        return (defaultString(firstName) + " " + defaultString(lastName)).trim();
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }
}

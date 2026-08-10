package com.nextapply.applications.service.template;

import com.nextapply.applications.dto.MessageTemplateSuggestionResponse;
import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.entity.ApplicationSkillAnalysis;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityContext;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityService;
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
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
    private static final Comparator<MessageTemplate> USER_TEMPLATE_ORDER =
            Comparator.comparing(MessageTemplate::getDisplayOrder).thenComparing(MessageTemplate::getName);

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final MessageTemplateRepository messageTemplateRepository;
    private final FollowUpFeasibilityService followUpFeasibilityService;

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

        FollowUpFeasibilityContext followUpContext = followUpFeasibilityService.resolve(application);
        ApplicationContact resolvedContact = resolveContact(action, followUpContext);
        PersonalizationContext personalization = resolvePersonalization(currentUser, application);
        TemplateSelectionContext selectionContext = new TemplateSelectionContext(
                action,
                application,
                followUpContext,
                resolvedContact,
                personalization
        );

        List<MessageTemplate> templates = resolveTemplates(currentUser, selectionContext);
        List<MessageTemplateSuggestionResponse> suggestions = templates.stream()
                .map(template -> toResponse(template, currentUser, application, resolvedContact, personalization))
                .toList();

        return new SuggestedMessageTemplatesResponse(
                action.getId(),
                action.getActionType(),
                action.getChannel(),
                resolvedContact == null ? null : resolvedContact.getId(),
                resolvedContact == null ? null : resolvedContact.getFullName(),
                suggestions.isEmpty() ? resolveEmptyStateTitle(selectionContext) : null,
                suggestions.isEmpty() ? resolveEmptyStateDescription(selectionContext) : null,
                suggestions
        );
    }

    private List<MessageTemplate> resolveTemplates(User currentUser, TemplateSelectionContext context) {
        List<MessageTemplate> visibleTemplates = findVisibleTemplates(currentUser, context.action());
        if (visibleTemplates.isEmpty()) {
            return List.of();
        }

        List<MessageTemplate> userTemplates = visibleTemplates.stream()
                .filter(template -> !template.isSystemTemplate())
                .sorted(USER_TEMPLATE_ORDER)
                .toList();

        List<MessageTemplateSystemKey> priority = prioritizedSystemKeys(context);
        Map<MessageTemplateSystemKey, Integer> priorityIndex = new LinkedHashMap<>();
        for (int index = 0; index < priority.size(); index++) {
            priorityIndex.put(priority.get(index), index);
        }

        List<MessageTemplate> systemTemplates = visibleTemplates.stream()
                .filter(MessageTemplate::isSystemTemplate)
                .filter(template -> isCompatibleSystemTemplate(template, context, priorityIndex))
                .sorted(Comparator
                        .comparingInt((MessageTemplate template) -> priorityIndex.getOrDefault(
                                MessageTemplateSystemKey.fromDatabaseValue(template.getTemplateKey()),
                                Integer.MAX_VALUE
                        ))
                        .thenComparingInt(MessageTemplate::getDisplayOrder)
                        .thenComparing(MessageTemplate::getName))
                .toList();

        List<MessageTemplate> ordered = new ArrayList<>(userTemplates.size() + systemTemplates.size());
        ordered.addAll(userTemplates);
        ordered.addAll(systemTemplates);
        return ordered;
    }

    private List<MessageTemplate> findVisibleTemplates(User currentUser, ApplicationAction action) {
        ApplicationActionType templateActionType = resolveTemplateActionType(action.getActionType());
        if (action.getChannel() == null) {
            return messageTemplateRepository.findVisibleByUserAndActionType(currentUser, templateActionType);
        }

        return messageTemplateRepository.findVisibleByUserAndActionTypeAndChannel(
                currentUser,
                templateActionType,
                action.getChannel()
        );
    }

    private boolean isCompatibleSystemTemplate(
            MessageTemplate template,
            TemplateSelectionContext context,
            Map<MessageTemplateSystemKey, Integer> priorityIndex
    ) {
        MessageTemplateSystemKey key = MessageTemplateSystemKey.fromDatabaseValue(template.getTemplateKey());
        if (key == null || !priorityIndex.containsKey(key)) {
            return false;
        }

        if (key.actionType() != resolveTemplateActionType(context.action().getActionType())) {
            return false;
        }

        if (key.channel() != context.actionChannel()) {
            return false;
        }

        return !key.requiresReliablePersonalization() || context.personalization().hasReliableSentence();
    }

    private List<MessageTemplateSystemKey> prioritizedSystemKeys(TemplateSelectionContext context) {
        if (context.actionChannel() == null) {
            return List.of();
        }

        return switch (context.action().getActionType()) {
            case FOLLOW_UP_1 -> followUp1Priority(context);
            case FOLLOW_UP_2 -> List.of(
                    MessageTemplateSystemKey.FOLLOW_UP_2_EMAIL_PERSONALIZED,
                    MessageTemplateSystemKey.FOLLOW_UP_2_EMAIL
            );
            case SEND_NUDGE, NUDGE -> nudgePriority(context);
            case FIND_CONTACT, SEND_CONNECTION_REQUEST, CHECK_PORTAL_STATUS, NOTE -> List.of();
        };
    }

    private List<MessageTemplateSystemKey> followUp1Priority(TemplateSelectionContext context) {
        if (context.actionChannel() != ApplicationActionChannel.EMAIL) {
            return List.of();
        }

        if (context.applicationChannel() == ApplicationChannel.DIRECT_EMAIL) {
            if (context.hasResolvedContact()) {
                return List.of(
                        MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED,
                        MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT,
                        MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED,
                        MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_DIRECT
                );
            }
            return List.of(
                    MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED,
                    MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_DIRECT
            );
        }

        if (context.hasResolvedContact()) {
            return List.of(
                    MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED,
                    MessageTemplateSystemKey.FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT,
                    MessageTemplateSystemKey.FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED,
                    MessageTemplateSystemKey.FOLLOW_UP_1_AFTER_PORTAL_APPLICATION
            );
        }

        return List.of(
                MessageTemplateSystemKey.FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED,
                MessageTemplateSystemKey.FOLLOW_UP_1_AFTER_PORTAL_APPLICATION
        );
    }

    private List<MessageTemplateSystemKey> nudgePriority(TemplateSelectionContext context) {
        if (context.actionChannel() == ApplicationActionChannel.LINKEDIN) {
            if (context.hasResolvedContact()) {
                return List.of(
                        MessageTemplateSystemKey.NUDGE_LINKEDIN_WITH_KNOWN_CONTACT,
                        MessageTemplateSystemKey.NUDGE_LINKEDIN
                );
            }
            return List.of(MessageTemplateSystemKey.NUDGE_LINKEDIN);
        }

        if (context.actionChannel() == ApplicationActionChannel.EMAIL && context.hasResolvedContact()) {
            return List.of(MessageTemplateSystemKey.FIRST_DIRECT_MESSAGE_AFTER_APPLICATION);
        }

        return List.of();
    }

    private ApplicationContact resolveContact(ApplicationAction action, FollowUpFeasibilityContext context) {
        if (action.getTargetContact() != null) {
            return action.getTargetContact();
        }

        if (action.getChannel() == ApplicationActionChannel.LINKEDIN) {
            return context.nudgeContact();
        }

        if (resolveTemplateActionType(action.getActionType()) == com.nextapply.applications.enums.ApplicationActionType.NUDGE) {
            return context.nudgeContact();
        }

        if (context.formalFollowUpContact() != null) {
            return context.formalFollowUpContact();
        }

        return context.contacts().stream().findFirst().orElse(null);
    }

    private MessageTemplateSuggestionResponse toResponse(
            MessageTemplate template,
            User currentUser,
            Application application,
            ApplicationContact contact,
            PersonalizationContext personalization
    ) {
        MessageTemplateSystemKey key = MessageTemplateSystemKey.fromDatabaseValue(template.getTemplateKey());
        Map<String, String> variables = buildVariables(currentUser, application, contact, personalization);
        String subject = MessageTemplateTextSupport.render(template.getSubjectTemplate(), variables);
        String body = MessageTemplateTextSupport.render(template.getBodyTemplate(), variables);
        PersonalizationSnapshot snapshot = buildPersonalizationSnapshot(subject, body, personalization, key);

        return new MessageTemplateSuggestionResponse(
                template.getId(),
                template.getName(),
                template.getActionType(),
                template.getChannel(),
                template.isSystemTemplate(),
                template.getTemplateKey(),
                key == null ? (template.isSystemTemplate() ? "Template système" : "Template personnalisé") : key.categoryLabel(),
                key == null ? null : key.description(),
                snapshot.variantStyle(),
                snapshot.personalizationSkills(),
                snapshot.usedFitStatement(),
                subject,
                body
        );
    }

    private Map<String, String> buildVariables(
            User currentUser,
            Application application,
            ApplicationContact contact,
            PersonalizationContext personalization
    ) {
        String contactFullName = contact == null ? "" : defaultString(contact.getFullName());
        String contactFirstName = extractFirstName(contactFullName);
        String fallbackContactName = "Madame, Monsieur";
        String candidateFirstName = defaultString(currentUser.getFirstName());
        String candidateLastName = defaultString(currentUser.getLastName());
        String candidateFullName = joinWithSpace(candidateFirstName, candidateLastName);
        String applicationChannelLabel = resolveApplicationChannelLabel(application);
        String applicationDate = formatDate(application.getApplicationDate());
        String applicationDateReference = applicationDate.isBlank()
                ? "récemment transmise"
                : "transmise le " + applicationDate;

        Map<String, String> variables = new LinkedHashMap<>();
        variables.put("companyName", defaultString(application.getCompanyName()));
        variables.put("jobTitle", defaultString(application.getJobTitle()));
        variables.put("applicationDate", applicationDate);
        variables.put("applicationDateReference", applicationDateReference);
        variables.put("applicationChannel", applicationChannelLabel);
        variables.put("applicationChannelLabel", applicationChannelLabel);
        variables.put("todayDate", formatDate(LocalDate.now()));
        variables.put("candidateFirstName", candidateFirstName);
        variables.put("candidateLastName", candidateLastName);
        variables.put("candidateFullName", candidateFullName);
        variables.put("userFirstName", candidateFirstName);
        variables.put("userLastName", candidateLastName);
        variables.put("userFullName", candidateFullName);
        variables.put("contactName", contactFullName.isBlank() ? fallbackContactName : contactFullName);
        variables.put("contactFullName", contactFullName.isBlank() ? fallbackContactName : contactFullName);
        variables.put("contactFirstName", contactFirstName.isBlank() ? fallbackContactName : contactFirstName);
        variables.put("contactRoleOrTitle", contact == null ? "" : defaultString(contact.getRoleOrTitle()));
        variables.put("contactGreeting", contactFirstName.isBlank() ? "Bonjour" : "Bonjour " + contactFirstName);
        variables.put("salutationLine", contactFirstName.isBlank() ? "Bonjour," : "Bonjour " + contactFirstName + ",");
        variables.put("mainSkills", joinHumanList(personalization.mainSkills()));
        variables.put("profileSummary", defaultString(personalization.professionalSummary()));
        variables.put("profileValueSentence", defaultString(personalization.sentence()));
        return variables;
    }

    private PersonalizationContext resolvePersonalization(User currentUser, Application application) {
        List<String> mainSkills = sanitizeStoredSkills(currentUser.getMainSkills(), 20);
        ApplicationSkillAnalysis skillAnalysis = application.getSkillAnalysis();
        List<String> requiredSkills = sanitizeStoredSkills(
                skillAnalysis == null ? application.getRequiredSkills() : skillAnalysis.getRequiredSkills(),
                20
        );
        List<String> relevantSkills = sanitizeStoredSkills(
                skillAnalysis == null ? application.getRelevantSkills() : skillAnalysis.getSelectedSkills(),
                4
        );
        List<String> matchingSkills = SkillTextSupport.intersectSkills(relevantSkills, requiredSkills);
        List<String> skillsForSentence = matchingSkills.isEmpty() ? relevantSkills : matchingSkills;
        String professionalSummary = SkillTextSupport.normalizePlainText(currentUser.getProfessionalSummary());
        String fitStatement = SkillTextSupport.normalizePlainText(application.getFitStatement());
        boolean hasJobDescription = SkillTextSupport.normalizePlainText(application.getJobDescription()) != null;

        if (fitStatement != null) {
            return new PersonalizationContext(
                    mainSkills,
                    professionalSummary,
                    requiredSkills,
                    relevantSkills,
                    fitStatement,
                    ensureSentence(fitStatement),
                    List.of(),
                    fitStatement,
                    true
            );
        }

        if (!skillsForSentence.isEmpty()) {
            String sentence = buildSkillsSentence(skillsForSentence, !requiredSkills.isEmpty() || hasJobDescription, !matchingSkills.isEmpty());
            return new PersonalizationContext(
                    mainSkills,
                    professionalSummary,
                    requiredSkills,
                    relevantSkills,
                    null,
                    sentence,
                    skillsForSentence,
                    null,
                    sentence != null
            );
        }

        if (professionalSummary != null) {
            return new PersonalizationContext(
                    mainSkills,
                    professionalSummary,
                    requiredSkills,
                    relevantSkills,
                    null,
                    ensureSentence(professionalSummary),
                    List.of(),
                    null,
                    true
            );
        }

        return new PersonalizationContext(
                mainSkills,
                professionalSummary,
                requiredSkills,
                relevantSkills,
                null,
                null,
                List.of(),
                null,
                false
        );
    }

    private PersonalizationSnapshot buildPersonalizationSnapshot(
            String subject,
            String body,
            PersonalizationContext personalization,
            MessageTemplateSystemKey key
    ) {
        String combined = defaultString(subject) + "\n" + defaultString(body);
        boolean sentenceUsed = containsText(combined, personalization.sentence());

        MessageTemplateVariantStyle variantStyle = key == null ? null : key.variantStyle();
        if (variantStyle == null && sentenceUsed) {
            variantStyle = MessageTemplateVariantStyle.PERSONALIZED;
        }

        if (!sentenceUsed) {
            return new PersonalizationSnapshot(variantStyle, List.of(), null);
        }

        List<String> usedSkills = personalization.skillsUsed().stream()
                .filter(skill -> SkillTextSupport.textContainsSkill(combined, skill))
                .toList();
        String usedFitStatement = containsText(combined, personalization.usedFitStatement())
                ? personalization.usedFitStatement()
                : null;

        return new PersonalizationSnapshot(variantStyle, usedSkills, usedFitStatement);
    }

    private String buildSkillsSentence(
            List<String> relevantSkills,
            boolean hasExplicitNeedSignals,
            boolean hasDirectMatch
    ) {
        String joinedSkills = joinHumanList(relevantSkills);
        if (joinedSkills.isBlank()) {
            return null;
        }

        if (hasDirectMatch) {
            return "Mon expérience en " + joinedSkills
                    + " semble cohérente avec les compétences recherchées pour ce poste.";
        }

        if (hasExplicitNeedSignals) {
            return "Mon expérience en " + joinedSkills
                    + " pourrait me permettre de contribuer rapidement sur ce poste.";
        }

        return "Mon expérience en " + joinedSkills + " pourrait être pertinente pour les missions du poste.";
    }

    private List<String> sanitizeStoredSkills(List<String> rawSkills, int maxCount) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }

        Map<String, String> ordered = new LinkedHashMap<>();
        for (String rawSkill : rawSkills) {
            String normalized = SkillTextSupport.normalizeSkillLabel(rawSkill);
            if (normalized == null) {
                continue;
            }
            ordered.putIfAbsent(SkillTextSupport.toMatchingKey(normalized), normalized);
            if (ordered.size() == maxCount) {
                break;
            }
        }

        return List.copyOf(ordered.values());
    }

    private String resolveApplicationChannelLabel(Application application) {
        if (application.getApplicationChannel() != null) {
            return application.getApplicationChannel().label();
        }

        if (application.getChannel() != null && !application.getChannel().isBlank()) {
            return application.getChannel().trim();
        }

        return "le canal utilisé";
    }

    private String resolveEmptyStateTitle(TemplateSelectionContext context) {
        if (context.actionChannel() == null) {
            return "Aucun canal de message défini.";
        }

        if (resolveTemplateActionType(context.action().getActionType()) == com.nextapply.applications.enums.ApplicationActionType.NUDGE
                && !context.hasResolvedContact()) {
            return "Contact requis avant préparation.";
        }

        return "Aucun template compatible.";
    }

    private String resolveEmptyStateDescription(TemplateSelectionContext context) {
        if (context.actionChannel() == null) {
            return "Cette action n'a pas encore de canal exploitable pour préparer un brouillon.";
        }

        if (resolveTemplateActionType(context.action().getActionType()) == com.nextapply.applications.enums.ApplicationActionType.NUDGE
                && !context.hasResolvedContact()) {
            return "Ajoute un contact avec un canal direct exploitable avant de préparer ce message.";
        }

        if (context.action().getActionType() == com.nextapply.applications.enums.ApplicationActionType.FOLLOW_UP_1
                && context.applicationChannel().isPortalLike()
                && !context.hasResolvedContact()) {
            return "Aucun brouillon spécifique n'est disponible tant qu'aucun contact fiable n'est rattaché à la candidature.";
        }

        return "Aucun brouillon pertinent n'a pu être généré pour ce contexte.";
    }

    private String formatDate(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMATTER.withLocale(Locale.FRANCE));
    }

    private ApplicationActionType resolveTemplateActionType(ApplicationActionType actionType) {
        return actionType == ApplicationActionType.SEND_NUDGE ? ApplicationActionType.NUDGE : actionType;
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

    private String joinHumanList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }

        if (values.size() == 1) {
            return values.getFirst();
        }

        if (values.size() == 2) {
            return values.get(0) + " et " + values.get(1);
        }

        return String.join(", ", values.subList(0, values.size() - 1)) + " et " + values.getLast();
    }

    private boolean containsText(String container, String snippet) {
        if (snippet == null || snippet.isBlank()) {
            return false;
        }

        String normalizedContainer = defaultString(container)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .toLowerCase(Locale.ROOT);
        String normalizedSnippet = snippet
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .trim()
                .toLowerCase(Locale.ROOT);
        return normalizedContainer.contains(normalizedSnippet);
    }

    private String ensureSentence(String value) {
        String normalized = defaultString(value).trim();
        if (normalized.isBlank()) {
            return null;
        }

        char lastCharacter = normalized.charAt(normalized.length() - 1);
        if (lastCharacter == '.' || lastCharacter == '!' || lastCharacter == '?' || lastCharacter == '…') {
            return normalized;
        }

        return normalized + ".";
    }

    private String defaultString(String value) {
        return value == null ? "" : value.trim();
    }

    private record TemplateSelectionContext(
            ApplicationAction action,
            Application application,
            FollowUpFeasibilityContext followUpContext,
            ApplicationContact resolvedContact,
            PersonalizationContext personalization
    ) {
        private boolean hasResolvedContact() {
            return resolvedContact != null;
        }

        private ApplicationChannel applicationChannel() {
            if (application == null || application.getApplicationChannel() == null) {
                return ApplicationChannel.UNKNOWN;
            }
            return application.getApplicationChannel();
        }

        private ApplicationActionChannel actionChannel() {
            return action == null ? null : action.getChannel();
        }
    }

    private record PersonalizationContext(
            List<String> mainSkills,
            String professionalSummary,
            List<String> requiredSkills,
            List<String> relevantSkills,
            String fitStatement,
            String sentence,
            List<String> skillsUsed,
            String usedFitStatement,
            boolean hasReliableSentence
    ) {
    }

    private record PersonalizationSnapshot(
            MessageTemplateVariantStyle variantStyle,
            List<String> personalizationSkills,
            String usedFitStatement
    ) {
    }
}

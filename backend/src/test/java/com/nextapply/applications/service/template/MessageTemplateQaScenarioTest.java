package com.nextapply.applications.service.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.CompleteActionRequest;
import com.nextapply.applications.dto.MessageTemplateSuggestionResponse;
import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.action.ActionLifecycleService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.action.FollowUpContinuationService;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityContext;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityService;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MessageTemplateQaScenarioTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private MessageTemplateRepository messageTemplateRepository;

    @Mock
    private FollowUpFeasibilityService followUpFeasibilityService;

    @Mock
    private FollowUpContinuationService followUpContinuationService;

    @Mock
    private ActionSyncService actionSyncService;

    @Mock
    private ActionReminderService actionReminderService;

    @InjectMocks
    private MessageTemplateSuggestionService messageTemplateSuggestionService;

    @InjectMocks
    private ActionLifecycleService actionLifecycleService;

    @Test
    void qaFollowUp1DirectEmailWithKnownContact() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.DIRECT_EMAIL,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                contact("Sarah Martin", "sarah@example.com", null),
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE
        ));

        assertEquals("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT", outcome.selectedTemplate().templateKey());
        assertEquals("Suivi de ma candidature - Developpeur .NET", outcome.selectedTemplate().subject());
        assertTrue(outcome.selectedTemplate().body().startsWith("Bonjour Sarah,"));
        assertTrue(outcome.selectedTemplate().body().contains("transmise le 22/07/2026 chez NextApply"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaFollowUp1DirectEmailWithoutKnownContact() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.DIRECT_EMAIL,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                null,
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE
        ));

        assertEquals("FOLLOW_UP_1_EMAIL_DIRECT", outcome.selectedTemplate().templateKey());
        assertEquals("Suivi de ma candidature - Developpeur .NET", outcome.selectedTemplate().subject());
        assertTrue(outcome.selectedTemplate().body().startsWith("Bonjour,"));
        assertFalse(outcome.selectedTemplate().body().contains("Sarah"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaPortalApplicationWithKnownRecruiter() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                contact("Nadia El Idrissi", "nadia@example.com", null),
                null,
                FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
        ));

        assertEquals("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT", outcome.selectedTemplate().templateKey());
        assertTrue(outcome.selectedTemplate().body().startsWith("Bonjour Nadia,"));
        assertFalse(outcome.selectedTemplate().body().contains("via Site entreprise"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaPortalApplicationWithoutContact() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                null,
                null,
                FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
        ));

        assertEquals("FOLLOW_UP_1_AFTER_PORTAL_APPLICATION", outcome.selectedTemplate().templateKey());
        assertTrue(outcome.selectedTemplate().body().startsWith("Bonjour,"));
        assertTrue(outcome.selectedTemplate().body().contains("transmise via Site entreprise"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaNudgeLinkedinWithContact() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.NUDGE,
                ApplicationActionChannel.LINKEDIN,
                ApplicationChannel.LINKEDIN_EASY_APPLY,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                null,
                contact("Karim Benali", null, "https://linkedin.com/in/karim-benali"),
                FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN
        ));

        assertEquals("NUDGE_LINKEDIN_WITH_KNOWN_CONTACT", outcome.selectedTemplate().templateKey());
        assertNull(outcome.selectedTemplate().subject());
        assertTrue(outcome.selectedTemplate().body().startsWith("Bonjour Karim,"));
        assertScenarioIsClean(outcome, false);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaFollowUp2UsesDedicatedLastFollowUpTemplate() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_2,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.DIRECT_EMAIL,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                contact("Sarah Martin", "sarah@example.com", null),
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE
        ));

        assertEquals("FOLLOW_UP_2_EMAIL", outcome.selectedTemplate().templateKey());
        assertEquals("Dernier suivi - Developpeur .NET", outcome.selectedTemplate().subject());
        assertTrue(outcome.selectedTemplate().body().contains("revenir une dernière fois"));
        assertTrue(outcome.selectedTemplate().body().contains("processus de recrutement était toujours en cours"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaUserWithoutMainSkillsDoesNotGetBrokenProfileSentence() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.DIRECT_EMAIL,
                LocalDate.of(2026, 7, 22),
                "Moussa",
                contact("Sarah Martin", "sarah@example.com", null),
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE
        ));

        assertEquals("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT", outcome.selectedTemplate().templateKey());
        assertFalse(outcome.selectedTemplate().body().contains("Je peux notamment contribuer"));
        assertFalse(outcome.selectedTemplate().body().contains("profileValueSentence"));
        assertFalse(outcome.selectedTemplate().body().contains("\n\n\n"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    @Test
    void qaApplicationWithoutUsableDateFallsBackToNaturalWording() {
        ScenarioOutcome outcome = runScenario(new ScenarioDefinition(
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                ApplicationChannel.DIRECT_EMAIL,
                null,
                "Moussa",
                contact("Sarah Martin", "sarah@example.com", null),
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE
        ));

        assertEquals("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT", outcome.selectedTemplate().templateKey());
        assertTrue(outcome.selectedTemplate().body().contains("récemment transmise chez NextApply"));
        assertFalse(outcome.selectedTemplate().body().contains("transmise le"));
        assertScenarioIsClean(outcome, true);
        assertSnapshotMatches(outcome);
    }

    private ScenarioOutcome runScenario(ScenarioDefinition scenario) {
        User user = buildUser(scenario.userFirstName());
        Application application = buildApplication(scenario.applicationChannel(), scenario.applicationDate());
        ApplicationAction action = buildAction(application, scenario.actionType(), scenario.actionChannel());

        List<MessageTemplate> visibleTemplates = buildVisibleTemplates(scenario.actionType(), scenario.actionChannel());
        FollowUpFeasibilityContext context = buildContext(application, scenario.formalContact(), scenario.nudgeContact(),
                scenario.followUpFeasibility());

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(followUpFeasibilityService.resolve(application)).thenReturn(context);
        when(messageTemplateRepository.findVisibleByUserAndActionTypeAndChannel(
                user,
                scenario.actionType(),
                scenario.actionChannel()
        )).thenReturn(visibleTemplates);

        SuggestedMessageTemplatesResponse suggestionResponse = messageTemplateSuggestionService.getSuggestedTemplates(
                user,
                application.getId(),
                action.getId()
        );

        MessageTemplateSuggestionResponse selectedTemplate = suggestionResponse.templates().getFirst();
        MessageTemplate selectedEntity = visibleTemplates.stream()
                .filter(template -> template.getId().equals(selectedTemplate.id()))
                .findFirst()
                .orElseThrow();

        when(messageTemplateRepository.findVisibleById(selectedEntity.getId(), user)).thenReturn(Optional.of(selectedEntity));
        if (scenario.actionType() == ApplicationActionType.FOLLOW_UP_1) {
            when(followUpContinuationService.ensureFollowUp2(application)).thenReturn(Optional.empty());
        }

        ApplicationActionResponse snapshotResponse = actionLifecycleService.markDone(
                user,
                action.getId(),
                new CompleteActionRequest(
                        "QA",
                        selectedEntity.getId(),
                        selectedTemplate.subject(),
                        selectedTemplate.body(),
                        selectedTemplate.variantStyle(),
                        selectedTemplate.personalizationSkills(),
                        selectedTemplate.usedFitStatement()
                )
        );

        return new ScenarioOutcome(action, selectedEntity, selectedTemplate, snapshotResponse);
    }

    private void assertScenarioIsClean(ScenarioOutcome outcome, boolean expectSubject) {
        if (expectSubject) {
            assertNotNull(outcome.selectedTemplate().subject());
            assertFalse(outcome.selectedTemplate().subject().contains("\\n"));
            assertFalse(outcome.selectedTemplate().subject().contains("{{"));
            assertFalse(outcome.selectedTemplate().subject().contains("null"));
        } else {
            assertNull(outcome.selectedTemplate().subject());
        }

        assertNotNull(outcome.selectedTemplate().body());
        assertFalse(outcome.selectedTemplate().body().contains("\\n"));
        assertFalse(outcome.selectedTemplate().body().contains("{{"));
        assertFalse(outcome.selectedTemplate().body().contains("null"));

        if (outcome.selectedTemplate().body().contains("\n")) {
            assertTrue(outcome.selectedTemplate().body().contains("\n\n"));
        }
    }

    private void assertSnapshotMatches(ScenarioOutcome outcome) {
        assertEquals(outcome.selectedEntity().getId(), outcome.action().getUsedMessageTemplateId());
        assertEquals(outcome.selectedEntity().getName(), outcome.action().getUsedMessageTemplateNameSnapshot());
        assertEquals(outcome.selectedTemplate().subject(), outcome.action().getMessageSubjectSnapshot());
        assertEquals(outcome.selectedTemplate().body(), outcome.action().getMessageBodySnapshot());

        assertEquals(outcome.selectedEntity().getId(), outcome.snapshotResponse().usedMessageTemplateId());
        assertEquals(outcome.selectedEntity().getName(), outcome.snapshotResponse().usedMessageTemplateNameSnapshot());
        assertEquals(outcome.selectedTemplate().subject(), outcome.snapshotResponse().messageSubjectSnapshot());
        assertEquals(outcome.selectedTemplate().body(), outcome.snapshotResponse().messageBodySnapshot());
    }

    private FollowUpFeasibilityContext buildContext(
            Application application,
            ContactDefinition formalContactDefinition,
            ContactDefinition nudgeContactDefinition,
            FollowUpFeasibility followUpFeasibility
    ) {
        ApplicationContact formalContact = formalContactDefinition == null
                ? null
                : buildContact(application, formalContactDefinition);
        ApplicationContact nudgeContact = nudgeContactDefinition == null
                ? null
                : buildContact(application, nudgeContactDefinition);

        List<ApplicationContact> contacts = new ArrayList<>();
        if (formalContact != null) {
            contacts.add(formalContact);
        }
        if (nudgeContact != null && contacts.stream().noneMatch(contact -> contact.getId().equals(nudgeContact.getId()))) {
            contacts.add(nudgeContact);
        }

        boolean hasKnownRecruiterEmail = formalContact != null && formalContact.getEmail() != null;
        boolean hasKnownRecruiterLinkedin = nudgeContact != null && nudgeContact.getLinkedinUrl() != null;

        return new FollowUpFeasibilityContext(
                application.getApplicationChannel(),
                followUpFeasibility,
                !contacts.isEmpty(),
                !contacts.isEmpty(),
                hasKnownRecruiterEmail,
                hasKnownRecruiterLinkedin,
                hasKnownRecruiterEmail,
                hasKnownRecruiterLinkedin,
                formalContact,
                nudgeContact,
                contacts
        );
    }

    private List<MessageTemplate> buildVisibleTemplates(
            ApplicationActionType actionType,
            ApplicationActionChannel actionChannel
    ) {
        if (actionType == ApplicationActionType.FOLLOW_UP_1 && actionChannel == ApplicationActionChannel.EMAIL) {
            return List.of(
                    buildTemplate("FOLLOW_UP_1_EMAIL_DIRECT"),
                    buildTemplate("FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED"),
                    buildTemplate("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT"),
                    buildTemplate("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED"),
                    buildTemplate("FOLLOW_UP_1_AFTER_PORTAL_APPLICATION"),
                    buildTemplate("FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED")
            );
        }

        if (actionType == ApplicationActionType.FOLLOW_UP_2 && actionChannel == ApplicationActionChannel.EMAIL) {
            return List.of(
                    buildTemplate("FOLLOW_UP_2_EMAIL"),
                    buildTemplate("FOLLOW_UP_2_EMAIL_PERSONALIZED")
            );
        }

        if (actionType == ApplicationActionType.NUDGE && actionChannel == ApplicationActionChannel.LINKEDIN) {
            return List.of(
                    buildTemplate("NUDGE_LINKEDIN_WITH_KNOWN_CONTACT"),
                    buildTemplate("NUDGE_LINKEDIN")
            );
        }

        if (actionType == ApplicationActionType.NUDGE && actionChannel == ApplicationActionChannel.EMAIL) {
            return List.of(buildTemplate("FIRST_DIRECT_MESSAGE_AFTER_APPLICATION"));
        }

        return List.of();
    }

    private MessageTemplate buildTemplate(String templateKey) {
        return switch (templateKey) {
            case "FOLLOW_UP_1_EMAIL_DIRECT" -> template(
                    templateKey,
                    "Relance concise - candidature directe",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    10,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED" -> template(
                    templateKey,
                    "Relance personnalisée - candidature directe",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    11,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                    {{profileValueSentence}}

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT" -> template(
                    templateKey,
                    "Relance concise - contact identifié",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    20,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT_PERSONALIZED" -> template(
                    templateKey,
                    "Relance personnalisée - contact identifié",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    21,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                    {{profileValueSentence}}

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_1_AFTER_PORTAL_APPLICATION" -> template(
                    templateKey,
                    "Relance concise - candidature via portail",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    30,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, transmise via {{applicationChannel}} chez {{companyName}}.

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_1_AFTER_PORTAL_APPLICATION_PERSONALIZED" -> template(
                    templateKey,
                    "Relance personnalisée - candidature via portail",
                    ApplicationActionType.FOLLOW_UP_1,
                    ApplicationActionChannel.EMAIL,
                    31,
                    "Suivi de ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, transmise via {{applicationChannel}} chez {{companyName}}.

                    {{profileValueSentence}}

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_2_EMAIL" -> template(
                    templateKey,
                    "Dernier suivi concis",
                    ApplicationActionType.FOLLOW_UP_2,
                    ApplicationActionChannel.EMAIL,
                    10,
                    "Dernier suivi - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir une dernière fois concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "FOLLOW_UP_2_EMAIL_PERSONALIZED" -> template(
                    templateKey,
                    "Dernier suivi personnalisé",
                    ApplicationActionType.FOLLOW_UP_2,
                    ApplicationActionChannel.EMAIL,
                    11,
                    "Dernier suivi - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je me permets de revenir une dernière fois concernant ma candidature au poste de {{jobTitle}} chez {{companyName}}.

                    {{profileValueSentence}}

                    Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            case "NUDGE_LINKEDIN" -> template(
                    templateKey,
                    "Nudge LinkedIn - court",
                    ApplicationActionType.NUDGE,
                    ApplicationActionChannel.LINKEDIN,
                    20,
                    null,
                    "Bonjour, je me permets de vous écrire suite à ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d’actualité, je serais ravi d’échanger brièvement. Merci, {{candidateFirstName}}"
            );
            case "NUDGE_LINKEDIN_WITH_KNOWN_CONTACT" -> template(
                    templateKey,
                    "Nudge LinkedIn - contact connu",
                    ApplicationActionType.NUDGE,
                    ApplicationActionChannel.LINKEDIN,
                    10,
                    null,
                    "Bonjour {{contactFirstName}}, je me permets de vous écrire suite à ma candidature au poste de {{jobTitle}} chez {{companyName}}. Si le sujet est toujours d’actualité, je serais ravi d’échanger brièvement. Merci, {{candidateFirstName}}"
            );
            case "FIRST_DIRECT_MESSAGE_AFTER_APPLICATION" -> template(
                    templateKey,
                    "Premier message direct après candidature",
                    ApplicationActionType.NUDGE,
                    ApplicationActionChannel.EMAIL,
                    10,
                    "Suite à ma candidature - {{jobTitle}}",
                    """
                    {{salutationLine}}

                    Je vous contacte directement à la suite de ma candidature au poste de {{jobTitle}} chez {{companyName}}.

                    {{profileValueSentence}}

                    Je reste disponible si un échange peut être utile pour la suite du recrutement.

                    Bien cordialement,
                    {{candidateFullName}}
                    """
            );
            default -> throw new IllegalArgumentException("Unsupported template key: " + templateKey);
        };
    }

    private MessageTemplate template(
            String templateKey,
            String name,
            ApplicationActionType actionType,
            ApplicationActionChannel channel,
            int displayOrder,
            String subjectTemplate,
            String bodyTemplate
    ) {
        MessageTemplate template = new MessageTemplate();
        template.setId(UUID.randomUUID());
        template.setTemplateKey(templateKey);
        template.setName(name);
        template.setActionType(actionType);
        template.setChannel(channel);
        template.setDisplayOrder(displayOrder);
        template.setSubjectTemplate(subjectTemplate);
        template.setBodyTemplate(bodyTemplate);
        template.setSystemTemplate(true);
        template.setActive(true);
        return template;
    }

    private User buildUser(String firstName) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFirstName(firstName);
        user.setLastName("Bouare");
        return user;
    }

    private Application buildApplication(ApplicationChannel applicationChannel, LocalDate applicationDate) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setCompanyName("NextApply");
        application.setJobTitle("Developpeur .NET");
        application.setApplicationDate(applicationDate);
        application.setApplicationChannel(applicationChannel);
        application.setChannel(applicationChannel.label());
        return application;
    }

    private ApplicationAction buildAction(
            Application application,
            ApplicationActionType actionType,
            ApplicationActionChannel actionChannel
    ) {
        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(actionType);
        action.setChannel(actionChannel);
        action.setStatus(ApplicationActionStatus.PENDING);
        return action;
    }

    private ApplicationContact buildContact(Application application, ContactDefinition definition) {
        ApplicationContact contact = new ApplicationContact();
        contact.setId(UUID.randomUUID());
        contact.setApplication(application);
        contact.setFullName(definition.fullName());
        contact.setEmail(definition.email());
        contact.setLinkedinUrl(definition.linkedinUrl());
        return contact;
    }

    private static ContactDefinition contact(String fullName, String email, String linkedinUrl) {
        return new ContactDefinition(fullName, email, linkedinUrl);
    }

    private record ScenarioDefinition(
            ApplicationActionType actionType,
            ApplicationActionChannel actionChannel,
            ApplicationChannel applicationChannel,
            LocalDate applicationDate,
            String userFirstName,
            ContactDefinition formalContact,
            ContactDefinition nudgeContact,
            FollowUpFeasibility followUpFeasibility
    ) {
    }

    private record ContactDefinition(String fullName, String email, String linkedinUrl) {
    }

    private record ScenarioOutcome(
            ApplicationAction action,
            MessageTemplate selectedEntity,
            MessageTemplateSuggestionResponse selectedTemplate,
            ApplicationActionResponse snapshotResponse
    ) {
    }
}

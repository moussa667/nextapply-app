package com.nextapply.applications.service.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.SuggestedMessageTemplatesResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationSkillAnalysis;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityContext;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MessageTemplatePersonalizationTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private MessageTemplateRepository messageTemplateRepository;

    @Mock
    private FollowUpFeasibilityService followUpFeasibilityService;

    @InjectMocks
    private MessageTemplateSuggestionService messageTemplateSuggestionService;

    @Test
    void personalizedFollowUpUsesOneNormalizedSkillAndKeepsAccents() {
        User user = buildUser(List.of(".net"), null);
        Application application = buildApplication();
        application.setRelevantSkills(List.of(".net"));

        SuggestedMessageTemplatesResponse response = suggest(user, application);

        assertEquals("FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED", response.templates().getFirst().templateKey());
        assertEquals(MessageTemplateVariantStyle.PERSONALIZED, response.templates().getFirst().variantStyle());
        assertEquals(List.of(".NET"), response.templates().getFirst().personalizationSkills());
        assertTrue(response.templates().getFirst().body().contains("Mon expérience en .NET pourrait être pertinente"));
        assertTrue(response.templates().getFirst().body().contains("était toujours en cours"));
        assertFalse(response.templates().getFirst().body().contains("{{"));
    }

    @Test
    void personalizedFollowUpFormatsTwoAndThreeSkillsWithoutBrokenPunctuation() {
        User user = buildUser(List.of(".net", "asp.net core", "postgres"), null);
        Application application = buildApplication();
        application.setRelevantSkills(List.of(".net", "asp.net core", "postgres"));

        SuggestedMessageTemplatesResponse response = suggest(user, application);

        assertTrue(response.templates().getFirst().body().contains(".NET, ASP.NET Core et PostgreSQL"));
        assertFalse(response.templates().getFirst().body().contains(", et"));
        assertFalse(response.templates().getFirst().body().contains("null"));
    }

    @Test
    void fitStatementTakesPriorityOverSkills() {
        User user = buildUser(List.of(".net", "postgres"), "Développeur backend orienté APIs.");
        Application application = buildApplication();
        application.setRelevantSkills(List.of(".net", "postgres"));
        application.setFitStatement("Mon expérience sur des APIs .NET en production pourrait être utile sur ce poste.");

        SuggestedMessageTemplatesResponse response = suggest(user, application);

        assertEquals("FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED", response.templates().getFirst().templateKey());
        assertTrue(response.templates().getFirst().body().contains("Mon expérience sur des APIs .NET en production pourrait être utile sur ce poste."));
        assertFalse(response.templates().getFirst().body().contains("Mon expérience en .NET et PostgreSQL"));
        assertEquals(
                "Mon expérience sur des APIs .NET en production pourrait être utile sur ce poste.",
                response.templates().getFirst().usedFitStatement()
        );
        assertTrue(response.templates().getFirst().personalizationSkills().isEmpty());
    }

    @Test
    void personalizedFollowUpUsesOnlyIntersectionWithRequiredSkills() {
        User user = buildUser(List.of(".net", "asp.net core", "postgres"), null);
        Application application = buildApplication();
        application.setRelevantSkills(List.of(".net", "asp.net core", "postgres"));
        application.setRequiredSkills(List.of("ASP.NET Core", "postgresql"));

        SuggestedMessageTemplatesResponse response = suggest(user, application);

        assertTrue(response.templates().getFirst().body().contains("ASP.NET Core et PostgreSQL semble cohérente avec les compétences recherchées"));
        assertFalse(response.templates().getFirst().body().contains("Mon expérience en .NET, ASP.NET Core et PostgreSQL"));
        assertEquals(List.of("ASP.NET Core", "PostgreSQL"), response.templates().getFirst().personalizationSkills());
    }

    @Test
    void noRelevantSkillFallsBackToProfessionalSummaryAndOtherwiseHidesSentence() {
        User userWithSummary = buildUser(List.of("Java"), "Développeur backend .NET orienté APIs.");
        Application application = buildApplication();
        application.setRelevantSkills(List.of());

        SuggestedMessageTemplatesResponse responseWithSummary = suggest(userWithSummary, application);
        assertTrue(responseWithSummary.templates().getFirst().body().contains("Développeur backend .NET orienté APIs."));

        User userWithoutSummary = buildUser(List.of(), null);
        SuggestedMessageTemplatesResponse responseWithoutSummary = suggest(userWithoutSummary, buildApplication());
        assertEquals("FOLLOW_UP_1_EMAIL_DIRECT", responseWithoutSummary.templates().getFirst().templateKey());
        assertFalse(responseWithoutSummary.templates().getFirst().body().contains("Mon expérience en"));
        assertFalse(responseWithoutSummary.templates().getFirst().body().contains("{{profileValueSentence}}"));
    }

    @Test
    void personalizedFollowUpPrefersSkillAnalysisSelectionAndSupportsFourSkills() {
        User user = buildUser(List.of(".net"), null);
        Application application = buildApplication();
        application.setRelevantSkills(List.of(".net"));
        application.setRequiredSkills(List.of(".net"));

        ApplicationSkillAnalysis analysis = new ApplicationSkillAnalysis();
        analysis.setSelectedSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"));
        analysis.setRequiredSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Docker"));
        application.setSkillAnalysis(analysis);

        SuggestedMessageTemplatesResponse response = suggest(user, application);

        assertTrue(response.templates().getFirst().body().contains("Java, Spring Boot, PostgreSQL et Docker"));
        assertFalse(response.templates().getFirst().body().contains("Mon expérience en .NET"));
        assertEquals(
                List.of("Java", "Spring Boot", "PostgreSQL", "Docker"),
                response.templates().getFirst().personalizationSkills()
        );
    }

    private SuggestedMessageTemplatesResponse suggest(User user, Application application) {
        ApplicationAction action = buildAction(application);

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.DIRECT_EMAIL,
                com.nextapply.applications.enums.FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                List.of()
        ));
        when(messageTemplateRepository.findVisibleByUserAndActionTypeAndChannel(
                user,
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL
        )).thenReturn(List.of(conciseDirectTemplate(), personalizedDirectTemplate()));

        return messageTemplateSuggestionService.getSuggestedTemplates(user, application.getId(), action.getId());
    }

    private User buildUser(List<String> mainSkills, String professionalSummary) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFirstName("Moussa");
        user.setLastName("Bouaré");
        user.setMainSkills(mainSkills);
        user.setProfessionalSummary(professionalSummary);
        return user;
    }

    private Application buildApplication() {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setCompanyName("NextApply");
        application.setJobTitle("Développeur .net");
        application.setApplicationDate(LocalDate.of(2026, 7, 22));
        application.setApplicationChannel(ApplicationChannel.DIRECT_EMAIL);
        application.setChannel(ApplicationChannel.DIRECT_EMAIL.label());
        application.setRelevantSkills(List.of());
        application.setRequiredSkills(List.of());
        return application;
    }

    private ApplicationAction buildAction(Application application) {
        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setChannel(ApplicationActionChannel.EMAIL);
        action.setStatus(ApplicationActionStatus.PENDING);
        return action;
    }

    private MessageTemplate conciseDirectTemplate() {
        return buildTemplate(
                "Relance concise - candidature directe",
                "FOLLOW_UP_1_EMAIL_DIRECT",
                10,
                """
                {{salutationLine}}

                Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                Bien cordialement,
                {{candidateFullName}}
                """
        );
    }

    private MessageTemplate personalizedDirectTemplate() {
        return buildTemplate(
                "Relance personnalisée - candidature directe",
                "FOLLOW_UP_1_EMAIL_DIRECT_PERSONALIZED",
                11,
                """
                {{salutationLine}}

                Je me permets de revenir vers vous concernant ma candidature au poste de {{jobTitle}}, {{applicationDateReference}} chez {{companyName}}.

                {{profileValueSentence}}

                Je souhaitais savoir si le processus de recrutement était toujours en cours. Je reste disponible pour échanger ou vous transmettre toute information complémentaire.

                Bien cordialement,
                {{candidateFullName}}
                """
        );
    }

    private MessageTemplate buildTemplate(String name, String templateKey, int displayOrder, String body) {
        MessageTemplate template = new MessageTemplate();
        template.setId(UUID.randomUUID());
        template.setName(name);
        template.setTemplateKey(templateKey);
        template.setActionType(ApplicationActionType.FOLLOW_UP_1);
        template.setChannel(ApplicationActionChannel.EMAIL);
        template.setSubjectTemplate("Suivi de ma candidature - {{jobTitle}}");
        template.setBodyTemplate(body);
        template.setDisplayOrder(displayOrder);
        template.setSystemTemplate(true);
        template.setActive(true);
        return template;
    }
}

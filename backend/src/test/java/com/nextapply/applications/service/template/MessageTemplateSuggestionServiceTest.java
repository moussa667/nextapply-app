package com.nextapply.applications.service.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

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
class MessageTemplateSuggestionServiceTest {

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
    void getSuggestedTemplatesPrioritizesKnownContactFollowUpAndRendersRealLineBreaks() {
        User user = buildUser();
        Application application = buildApplication(ApplicationChannel.DIRECT_EMAIL);
        ApplicationContact contact = buildContact(application, "Sarah Martin", "sarah@example.com", null);
        ApplicationAction action = buildAction(application, ApplicationActionType.FOLLOW_UP_1, ApplicationActionChannel.EMAIL);
        action.setTargetContact(contact);

        MessageTemplate directTemplate = buildSystemTemplate(
                "Relance concise - candidature directe",
                "FOLLOW_UP_1_EMAIL_DIRECT",
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                "Suivi",
                "{{salutationLine}}\\n\\nJe reviens vers vous pour {{jobTitle}} chez {{companyName}}.\\n\\nBien cordialement,\\n{{candidateFullName}}",
                10
        );
        MessageTemplate knownContactTemplate = buildSystemTemplate(
                "Relance concise - contact identifié",
                "FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT",
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                "Suivi",
                "{{salutationLine}}\\n\\nJe me permets de vous recontacter pour {{jobTitle}} chez {{companyName}}.\\n\\nBien cordialement,\\n{{candidateFullName}}",
                20
        );

        stubApplicationLookup(user, application, action);
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.DIRECT_EMAIL,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                true,
                true,
                true,
                false,
                true,
                false,
                false,
                false,
                contact,
                contact,
                null,
                List.of(contact)
        ));
        when(messageTemplateRepository.findVisibleByUserAndActionTypeAndChannel(
                user,
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL
        )).thenReturn(List.of(directTemplate, knownContactTemplate));

        SuggestedMessageTemplatesResponse response = messageTemplateSuggestionService.getSuggestedTemplates(
                user,
                application.getId(),
                action.getId()
        );

        assertEquals(2, response.templates().size());
        assertEquals("FOLLOW_UP_1_EMAIL_WITH_KNOWN_CONTACT", response.templates().getFirst().templateKey());
        assertTrue(response.templates().getFirst().body().contains("\n\n"));
        assertFalse(response.templates().getFirst().body().contains("\\n"));
        assertFalse(response.templates().getFirst().body().contains("{{"));
    }

    @Test
    void getSuggestedTemplatesKeepsPortalSpecificTemplateWhenNoContactIsResolved() {
        User user = buildUser();
        Application application = buildApplication(ApplicationChannel.COMPANY_WEBSITE);
        application.setRecruiterEmailKnown(true);
        ApplicationAction action = buildAction(application, ApplicationActionType.FOLLOW_UP_1, ApplicationActionChannel.EMAIL);

        MessageTemplate directTemplate = buildSystemTemplate(
                "Relance concise - candidature directe",
                "FOLLOW_UP_1_EMAIL_DIRECT",
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                "Suivi",
                "Direct",
                10
        );
        MessageTemplate portalTemplate = buildSystemTemplate(
                "Relance concise - candidature via portail",
                "FOLLOW_UP_1_AFTER_PORTAL_APPLICATION",
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionChannel.EMAIL,
                "Suivi",
                "Portal",
                30
        );

        stubApplicationLookup(user, application, action);
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.COMPANY_WEBSITE,
                FollowUpFeasibility.FOLLOW_UP_POSSIBLE_IF_CONTACT_KNOWN,
                false,
                true,
                true,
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
        )).thenReturn(List.of(directTemplate, portalTemplate));

        SuggestedMessageTemplatesResponse response = messageTemplateSuggestionService.getSuggestedTemplates(
                user,
                application.getId(),
                action.getId()
        );

        assertEquals(1, response.templates().size());
        assertEquals("FOLLOW_UP_1_AFTER_PORTAL_APPLICATION", response.templates().getFirst().templateKey());
    }

    @Test
    void getSuggestedTemplatesReturnsExplicitEmptyStateWhenContactIsRequired() {
        User user = buildUser();
        Application application = buildApplication(ApplicationChannel.COMPANY_WEBSITE);
        ApplicationAction action = buildAction(application, ApplicationActionType.NUDGE, ApplicationActionChannel.EMAIL);

        MessageTemplate firstDirectMessageTemplate = buildSystemTemplate(
                "Premier message direct apres candidature",
                "FIRST_DIRECT_MESSAGE_AFTER_APPLICATION",
                ApplicationActionType.NUDGE,
                ApplicationActionChannel.EMAIL,
                "Suite",
                "Body",
                10
        );

        stubApplicationLookup(user, application, action);
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.COMPANY_WEBSITE,
                FollowUpFeasibility.PORTAL_ONLY,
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
                ApplicationActionType.NUDGE,
                ApplicationActionChannel.EMAIL
        )).thenReturn(List.of(firstDirectMessageTemplate));

        SuggestedMessageTemplatesResponse response = messageTemplateSuggestionService.getSuggestedTemplates(
                user,
                application.getId(),
                action.getId()
        );

        assertTrue(response.templates().isEmpty());
        assertEquals("Contact requis avant préparation.", response.emptyStateTitle());
        assertTrue(response.emptyStateDescription().contains("Ajoute un contact"));
    }

    private void stubApplicationLookup(User user, Application application, ApplicationAction action) {
        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
    }

    private User buildUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setFirstName("Moussa");
        user.setLastName("Bouare");
        return user;
    }

    private Application buildApplication(ApplicationChannel applicationChannel) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setCompanyName("NextApply");
        application.setJobTitle("Developpeur .NET");
        application.setApplicationDate(LocalDate.of(2026, 7, 22));
        application.setApplicationChannel(applicationChannel);
        application.setChannel(applicationChannel.label());
        return application;
    }

    private ApplicationAction buildAction(
            Application application,
            ApplicationActionType actionType,
            ApplicationActionChannel channel
    ) {
        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(actionType);
        action.setChannel(channel);
        action.setStatus(ApplicationActionStatus.PENDING);
        return action;
    }

    private ApplicationContact buildContact(
            Application application,
            String fullName,
            String email,
            String linkedinUrl
    ) {
        ApplicationContact contact = new ApplicationContact();
        contact.setId(UUID.randomUUID());
        contact.setApplication(application);
        contact.setFullName(fullName);
        contact.setEmail(email);
        contact.setLinkedinUrl(linkedinUrl);
        return contact;
    }

    private MessageTemplate buildSystemTemplate(
            String name,
            String templateKey,
            ApplicationActionType actionType,
            ApplicationActionChannel channel,
            String subject,
            String body,
            int displayOrder
    ) {
        MessageTemplate template = new MessageTemplate();
        template.setId(UUID.randomUUID());
        template.setName(name);
        template.setTemplateKey(templateKey);
        template.setActionType(actionType);
        template.setChannel(channel);
        template.setSubjectTemplate(subject);
        template.setBodyTemplate(body);
        template.setDisplayOrder(displayOrder);
        template.setSystemTemplate(true);
        template.setActive(true);
        return template;
    }
}

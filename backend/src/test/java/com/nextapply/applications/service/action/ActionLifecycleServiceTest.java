package com.nextapply.applications.service.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.CompleteActionRequest;
import com.nextapply.applications.dto.RescheduleActionRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.MessageTemplate;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.MessageTemplateVariantStyle;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.MessageTemplateRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ActionLifecycleServiceTest {

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private ApplicationActionPlanningService planningService;

    @Mock
    private MessageTemplateRepository messageTemplateRepository;

    @Mock
    private ActionReminderService actionReminderService;

    @Mock
    private com.nextapply.applications.service.recommendation.WorkingDayService workingDayService;

    @InjectMocks
    private ActionLifecycleService actionLifecycleService;

    @Test
    void markDoneCompletesFollowUp1AndTriggersContinuation() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setReasoningSummary("Startup + 4 jours ouvrés écoulés.");

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(actionRepository.findById(action.getId())).thenReturn(Optional.of(action));
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CompleteActionRequest request = new CompleteActionRequest("Email sent", null, null, null, null, null, null);

        ApplicationActionResponse response = actionLifecycleService.markDone(user, action.getId(), request);

        assertEquals(ApplicationActionStatus.DONE, action.getStatus());
        assertNotNull(action.getCompletedAt());
        assertTrue(action.getReasoningSummary().contains("Completion note: Email sent"));
        assertEquals(ApplicationActionStatus.DONE, response.status());
        verify(planningService).reconcile(application);
    }

    @Test
    void markCanceledRejectsAlreadyCompletedAction() {
        User user = new User();
        user.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setStatus(ApplicationActionStatus.DONE);

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> actionLifecycleService.markCanceled(user, action.getId(), null)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void markDoneStoresMessageSnapshot() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.NUDGE);
        action.setStatus(ApplicationActionStatus.PENDING);

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(actionRepository.findById(action.getId())).thenReturn(Optional.of(action));
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MessageTemplate template = new MessageTemplate();
        template.setId(UUID.randomUUID());
        template.setName("Nudge LinkedIn - contact connu");
        template.setActionType(ApplicationActionType.NUDGE);
        template.setChannel(ApplicationActionChannel.EMAIL);
        when(messageTemplateRepository.findVisibleById(template.getId(), user)).thenReturn(Optional.of(template));

        ApplicationActionResponse response = actionLifecycleService.markDone(
                user,
                action.getId(),
                new CompleteActionRequest(
                        "Done",
                        template.getId(),
                        "Objet",
                        "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste.",
                        MessageTemplateVariantStyle.PERSONALIZED,
                        List.of(".NET", "PostgreSQL", "Spring Boot"),
                        "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste."
                )
        );

        assertEquals(template.getId(), action.getUsedMessageTemplateId());
        assertEquals("Nudge LinkedIn - contact connu", action.getUsedMessageTemplateNameSnapshot());
        assertEquals("Objet", action.getMessageSubjectSnapshot());
        assertEquals(
                "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste.",
                action.getMessageBodySnapshot()
        );
        assertEquals(MessageTemplateVariantStyle.PERSONALIZED, action.getMessageVariantSnapshot());
        assertEquals(List.of(".NET", "PostgreSQL"), action.getMessagePersonalizationSkillsSnapshot());
        assertEquals(
                "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste.",
                action.getUsedFitStatementSnapshot()
        );
        assertEquals(template.getId(), response.usedMessageTemplateId());
        assertEquals("Nudge LinkedIn - contact connu", response.usedMessageTemplateNameSnapshot());
        assertEquals("Objet", response.messageSubjectSnapshot());
        assertEquals(
                "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste.",
                response.messageBodySnapshot()
        );
        assertEquals(MessageTemplateVariantStyle.PERSONALIZED, response.messageVariantSnapshot());
        assertEquals(List.of(".NET", "PostgreSQL"), response.messagePersonalizationSkillsSnapshot());
        assertEquals(
                "Mon expérience en .NET et PostgreSQL pourrait être pertinente pour les missions du poste.",
                response.usedFitStatementSnapshot()
        );
    }

    @Test
    void markDoneNormalizesEscapedNewlinesAndRemovesRawPlaceholdersFromSnapshot() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.NUDGE);
        action.setStatus(ApplicationActionStatus.PENDING);

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(actionRepository.findById(action.getId())).thenReturn(Optional.of(action));
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        actionLifecycleService.markDone(
                user,
                action.getId(),
                new CompleteActionRequest(null, null, "Objet\\n{{missing}}", "Bonjour,\\n\\n{{missing}}Merci", null, null, null)
        );

        assertEquals("Objet", action.getMessageSubjectSnapshot());
        assertEquals("Bonjour,\n\nMerci", action.getMessageBodySnapshot());
    }

    @Test
    void markDoneRejectsUnknownMessageTemplate() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.NUDGE);
        action.setStatus(ApplicationActionStatus.PENDING);

        UUID templateId = UUID.randomUUID();

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(messageTemplateRepository.findVisibleById(templateId, user)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> actionLifecycleService.markDone(
                        user,
                        action.getId(),
                        new CompleteActionRequest("Done", templateId, "Objet", "Corps", null, null, null)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void reschedulePreservesOriginalTargetDateAndNormalizesWindow() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(java.time.LocalDate.of(2026, 8, 10));
        action.setTargetDate(java.time.LocalDate.of(2026, 8, 10));

        when(actionRepository.findByIdAndApplication_User(action.getId(), user)).thenReturn(Optional.of(action));
        when(actionRepository.findById(action.getId())).thenReturn(Optional.of(action));
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(workingDayService.nextWorkingDayOnOrAfter(java.time.LocalDate.of(2026, 8, 15)))
                .thenReturn(java.time.LocalDate.of(2026, 8, 17));
        when(workingDayService.addWorkingDays(java.time.LocalDate.of(2026, 8, 17), 2))
                .thenReturn(java.time.LocalDate.of(2026, 8, 19));

        ApplicationActionResponse response = actionLifecycleService.reschedule(
                user,
                action.getId(),
                new RescheduleActionRequest(java.time.LocalDate.of(2026, 8, 15))
        );

        assertEquals(java.time.LocalDate.of(2026, 8, 10), action.getOriginalTargetDate());
        assertEquals(java.time.LocalDate.of(2026, 8, 17), action.getTargetDate());
        assertEquals(java.time.LocalDate.of(2026, 8, 17), action.getRecommendedFrom());
        assertEquals(java.time.LocalDate.of(2026, 8, 19), action.getRecommendedUntil());
        assertTrue(action.isManuallyRescheduled());
        assertEquals(java.time.LocalDate.of(2026, 8, 17), response.targetDate());
        verify(planningService).reconcile(application);
    }
}

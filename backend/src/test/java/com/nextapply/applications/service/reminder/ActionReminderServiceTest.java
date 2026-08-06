package com.nextapply.applications.service.reminder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.InAppReminderResponse;
import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderStatus;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ActionReminderRepository;
import com.nextapply.users.entity.User;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActionReminderServiceTest {

    @Mock
    private ActionReminderRepository reminderRepository;

    @Mock
    private ActionReminderNotificationService notificationService;

    @InjectMocks
    private ActionReminderService actionReminderService;

    @Test
    void syncRemindersForFuturePendingActionCreatesExpectedReminderSet() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");
        setField(actionReminderService, "dayBeforeHour", 9);
        setField(actionReminderService, "sameDayHour", 8);
        setField(actionReminderService, "overdueHour", 10);

        ApplicationAction action = buildPendingAction(LocalDate.now().plusDays(2));

        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)).thenReturn(List.of());
        when(reminderRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        actionReminderService.syncRemindersForAction(action);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ActionReminder>> captor = ArgumentCaptor.forClass(List.class);
        verify(reminderRepository).saveAll(captor.capture());

        List<ActionReminder> savedReminders = captor.getValue();
        assertEquals(3, savedReminders.size());
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.DAY_BEFORE
                        && reminder.getChannel() == ActionReminderChannel.EMAIL
                        && reminder.getStatus() == ActionReminderStatus.PENDING
        ));
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.SAME_DAY
                        && reminder.getChannel() == ActionReminderChannel.IN_APP
                        && reminder.getStatus() == ActionReminderStatus.PENDING
        ));
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.OVERDUE_NUDGE
                        && reminder.getChannel() == ActionReminderChannel.IN_APP
                        && reminder.getStatus() == ActionReminderStatus.PENDING
        ));
    }

    @Test
    void cancelActiveRemindersCancelsPendingAndUnreadInAppRemindersOnly() {
        ApplicationAction action = buildPendingAction(LocalDate.now());

        ActionReminder pendingEmail = new ActionReminder();
        pendingEmail.setAction(action);
        pendingEmail.setStatus(ActionReminderStatus.PENDING);
        pendingEmail.setChannel(ActionReminderChannel.EMAIL);

        ActionReminder unreadInApp = new ActionReminder();
        unreadInApp.setAction(action);
        unreadInApp.setStatus(ActionReminderStatus.SENT);
        unreadInApp.setChannel(ActionReminderChannel.IN_APP);
        unreadInApp.setSentAt(Instant.now());

        ActionReminder sentEmail = new ActionReminder();
        sentEmail.setAction(action);
        sentEmail.setStatus(ActionReminderStatus.SENT);
        sentEmail.setChannel(ActionReminderChannel.EMAIL);
        sentEmail.setSentAt(Instant.now());

        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)).thenReturn(
                List.of(pendingEmail, unreadInApp, sentEmail)
        );

        actionReminderService.cancelActiveReminders(action, "Action no longer valid.");

        assertEquals(ActionReminderStatus.CANCELED, pendingEmail.getStatus());
        assertEquals(ActionReminderStatus.CANCELED, unreadInApp.getStatus());
        assertEquals(ActionReminderStatus.SENT, sentEmail.getStatus());
    }

    @Test
    void syncRemindersDoesNotRecreateAlreadyDeliveredReminderWithSameSchedule() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");
        setField(actionReminderService, "dayBeforeHour", 9);
        setField(actionReminderService, "sameDayHour", 8);
        setField(actionReminderService, "overdueHour", 10);

        ApplicationAction action = buildPendingAction(LocalDate.now());

        ActionReminder deliveredInAppReminder = new ActionReminder();
        deliveredInAppReminder.setAction(action);
        deliveredInAppReminder.setReminderType(ActionReminderType.SAME_DAY);
        deliveredInAppReminder.setChannel(ActionReminderChannel.IN_APP);
        deliveredInAppReminder.setStatus(ActionReminderStatus.SENT);
        deliveredInAppReminder.setScheduledFor(
                LocalDate.now().atTime(8, 0).atZone(java.time.ZoneId.of("UTC")).toInstant()
        );
        deliveredInAppReminder.setSentAt(Instant.now());

        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)).thenReturn(
                List.of(deliveredInAppReminder)
        );
        when(reminderRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        actionReminderService.syncRemindersForAction(action);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ActionReminder>> captor = ArgumentCaptor.forClass(List.class);
        verify(reminderRepository).saveAll(captor.capture());

        long sameDayInAppCount = captor.getValue().stream()
                .filter(reminder -> reminder.getReminderType() == ActionReminderType.SAME_DAY)
                .filter(reminder -> reminder.getChannel() == ActionReminderChannel.IN_APP)
                .count();

        assertEquals(1L, sameDayInAppCount);
        assertEquals(ActionReminderStatus.SENT, deliveredInAppReminder.getStatus());
    }

    @Test
    void deliverDueRemindersSendsValidEmailAndCancelsInvalidReminder() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");
        setField(actionReminderService, "dayBeforeHour", 9);
        setField(actionReminderService, "sameDayHour", 8);
        setField(actionReminderService, "overdueHour", 10);

        ApplicationAction validAction = buildPendingAction(LocalDate.now());
        ActionReminder validReminder = new ActionReminder();
        validReminder.setAction(validAction);
        validReminder.setReminderType(ActionReminderType.SAME_DAY);
        validReminder.setChannel(ActionReminderChannel.EMAIL);
        validReminder.setStatus(ActionReminderStatus.PENDING);
        validReminder.setScheduledFor(Instant.now().minusSeconds(60));

        ApplicationAction invalidAction = buildPendingAction(LocalDate.now());
        invalidAction.setStatus(ApplicationActionStatus.DONE);

        ActionReminder invalidReminder = new ActionReminder();
        invalidReminder.setAction(invalidAction);
        invalidReminder.setReminderType(ActionReminderType.SAME_DAY);
        invalidReminder.setChannel(ActionReminderChannel.IN_APP);
        invalidReminder.setStatus(ActionReminderStatus.PENDING);
        invalidReminder.setScheduledFor(Instant.now().minusSeconds(60));

        when(reminderRepository.findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                any(),
                any()
        )).thenReturn(List.of(validReminder, invalidReminder));
        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(invalidAction)).thenReturn(
                List.of(invalidReminder)
        );

        actionReminderService.deliverDueReminders();

        verify(notificationService).sendReminderEmail(validReminder);
        assertEquals(ActionReminderStatus.SENT, validReminder.getStatus());
        assertNotNull(validReminder.getSentAt());
        assertEquals(ActionReminderStatus.CANCELED, invalidReminder.getStatus());
    }

    @Test
    void markInAppReminderReadSetsReadAt() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = buildApplication(user);

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.NUDGE);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(LocalDate.now());

        ActionReminder reminder = new ActionReminder();
        reminder.setId(UUID.randomUUID());
        reminder.setAction(action);
        reminder.setReminderType(ActionReminderType.SAME_DAY);
        reminder.setChannel(ActionReminderChannel.IN_APP);
        reminder.setStatus(ActionReminderStatus.SENT);
        reminder.setSentAt(Instant.now());
        reminder.setReadAt(null);

        when(reminderRepository.findByIdAndAction_Application_User(reminder.getId(), user)).thenReturn(
                Optional.of(reminder)
        );

        InAppReminderResponse response = actionReminderService.markInAppReminderRead(user, reminder.getId());

        assertNotNull(reminder.getReadAt());
        assertEquals(reminder.getId(), response.id());
        assertEquals(application.getId(), response.applicationId());
    }

    private ApplicationAction buildPendingAction(LocalDate recommendedFor) {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = buildApplication(user);

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(recommendedFor);
        return action;
    }

    private Application buildApplication(User user) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Backend Engineer");
        application.setArchived(false);
        application.setDoNotFollowUp(false);
        return application;
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}

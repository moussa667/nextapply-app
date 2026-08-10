package com.nextapply.applications.service.reminder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.InAppReminderResponse;
import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderStatus;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ActionReminderRepository;
import com.nextapply.users.entity.User;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
        assertEquals(2, savedReminders.size());
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.SAME_DAY
                        && reminder.getChannel() == ActionReminderChannel.EMAIL
                        && reminder.getStatus() == ActionReminderStatus.PENDING
        ));
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.SAME_DAY
                        && reminder.getChannel() == ActionReminderChannel.IN_APP
                        && reminder.getStatus() == ActionReminderStatus.PENDING
        ));
    }

    @Test
    void syncRemindersForReinforcedActionAddsOverdueInAppReminder() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");
        setField(actionReminderService, "sameDayHour", 8);
        setField(actionReminderService, "overdueHour", 10);

        ApplicationAction action = buildPendingAction(LocalDate.now().plusDays(2));
        action.setReminderMode(ApplicationActionReminderMode.REINFORCED);
        action.setRecommendedUntil(action.getRecommendedFor().plusDays(2));

        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)).thenReturn(List.of());
        when(reminderRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        actionReminderService.syncRemindersForAction(action);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ActionReminder>> captor = ArgumentCaptor.forClass(List.class);
        verify(reminderRepository).saveAll(captor.capture());

        List<ActionReminder> savedReminders = captor.getValue();
        assertEquals(3, savedReminders.size());
        assertTrue(savedReminders.stream().anyMatch(reminder ->
                reminder.getReminderType() == ActionReminderType.OVERDUE_NUDGE
                        && reminder.getChannel() == ActionReminderChannel.IN_APP
        ));
    }

    @Test
    void syncRemindersForInAppOnlyActionAvoidsEmailReminder() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");
        setField(actionReminderService, "sameDayHour", 8);

        ApplicationAction action = buildPendingAction(LocalDate.now().plusDays(2));
        action.setReminderMode(ApplicationActionReminderMode.IN_APP_ONLY);

        when(reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)).thenReturn(List.of());
        when(reminderRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        actionReminderService.syncRemindersForAction(action);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ActionReminder>> captor = ArgumentCaptor.forClass(List.class);
        verify(reminderRepository).saveAll(captor.capture());

        List<ActionReminder> savedReminders = captor.getValue();
        assertEquals(1, savedReminders.size());
        assertEquals(ActionReminderChannel.IN_APP, savedReminders.getFirst().getChannel());
        assertEquals(ActionReminderType.SAME_DAY, savedReminders.getFirst().getReminderType());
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
        when(reminderRepository
                .existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
                        eq(validAction.getApplication().getUser()),
                        eq(ActionReminderChannel.EMAIL),
                        eq(ActionReminderType.SAME_DAY),
                        eq(ActionReminderStatus.SENT),
                        any(),
                        any()
                ))
                .thenReturn(false);

        actionReminderService.deliverDueReminders();

        verify(notificationService).sendReminderEmailBatch(List.of(validReminder));
        assertEquals(ActionReminderStatus.SENT, validReminder.getStatus());
        assertNotNull(validReminder.getSentAt());
        assertEquals(ActionReminderStatus.CANCELED, invalidReminder.getStatus());
    }

    @Test
    void deliverDueRemindersGroupsMultipleEmailRemindersIntoOneEmailPerSubject() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");

        ApplicationAction firstAction = buildPendingAction(LocalDate.now());
        firstAction.setActionType(ApplicationActionType.NUDGE);

        ApplicationAction secondAction = buildPendingAction(LocalDate.now());
        secondAction.setApplication(firstAction.getApplication());
        secondAction.setActionType(ApplicationActionType.FOLLOW_UP_1);

        ActionReminder firstReminder = buildDueEmailReminder(firstAction);
        firstReminder.setCreatedAt(Instant.now().minusSeconds(60));

        ActionReminder secondReminder = buildDueEmailReminder(secondAction);
        secondReminder.setCreatedAt(Instant.now().minusSeconds(30));

        when(reminderRepository.findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                any(),
                any()
        )).thenReturn(List.of(firstReminder, secondReminder));
        when(reminderRepository
                .existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
                        eq(firstAction.getApplication().getUser()),
                        eq(ActionReminderChannel.EMAIL),
                        eq(ActionReminderType.SAME_DAY),
                        eq(ActionReminderStatus.SENT),
                        any(),
                        any()
                ))
                .thenReturn(false);

        actionReminderService.deliverDueReminders();

        verify(notificationService).sendReminderEmailBatch(List.of(firstReminder, secondReminder));
        assertEquals(ActionReminderStatus.SENT, firstReminder.getStatus());
        assertEquals(ActionReminderStatus.SENT, secondReminder.getStatus());
        assertNotNull(firstReminder.getSentAt());
        assertNotNull(secondReminder.getSentAt());
    }

    @Test
    void deliverDueRemindersSkipsEmailWhenSubjectAlreadySentToday() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");

        ApplicationAction action = buildPendingAction(LocalDate.now());
        ActionReminder reminder = buildDueEmailReminder(action);

        when(reminderRepository.findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                any(),
                any()
        )).thenReturn(List.of(reminder));
        when(reminderRepository
                .existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
                        eq(action.getApplication().getUser()),
                        eq(ActionReminderChannel.EMAIL),
                        eq(ActionReminderType.SAME_DAY),
                        eq(ActionReminderStatus.SENT),
                        any(),
                        any()
                ))
                .thenReturn(true);

        actionReminderService.deliverDueReminders();

        verify(notificationService, never()).sendReminderEmailBatch(any());
        assertEquals(ActionReminderStatus.CANCELED, reminder.getStatus());
        assertEquals("An email reminder with this subject was already sent today.", reminder.getFailureReason());
        assertNull(reminder.getSentAt());
    }

    @Test
    void deliverDueRemindersKeepsEmailReminderRetryableUntilUserVerifiesEmail() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");

        ApplicationAction action = buildPendingAction(LocalDate.now());
        action.getApplication().getUser().setEmailVerified(false);
        ActionReminder reminder = buildDueEmailReminder(action);

        when(reminderRepository.findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                any(),
                any()
        )).thenReturn(List.of(reminder));

        actionReminderService.deliverDueReminders();

        verify(notificationService, never()).sendReminderEmailBatch(any());
        assertEquals(ActionReminderStatus.FAILED, reminder.getStatus());
        assertEquals("User email address is not verified.", reminder.getFailureReason());
        assertNull(reminder.getSentAt());
    }

    @Test
    void deliverDueRemindersCancelsDuplicateEmailReminderRowsForSameAction() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");

        ApplicationAction action = buildPendingAction(LocalDate.now());

        ActionReminder firstReminder = buildDueEmailReminder(action);
        firstReminder.setCreatedAt(Instant.now().minusSeconds(60));

        ActionReminder duplicateReminder = buildDueEmailReminder(action);
        duplicateReminder.setCreatedAt(Instant.now().minusSeconds(30));

        when(reminderRepository.findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                any(),
                any()
        )).thenReturn(List.of(firstReminder, duplicateReminder));
        when(reminderRepository
                .existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
                        eq(action.getApplication().getUser()),
                        eq(ActionReminderChannel.EMAIL),
                        eq(ActionReminderType.SAME_DAY),
                        eq(ActionReminderStatus.SENT),
                        any(),
                        any()
                ))
                .thenReturn(false);

        actionReminderService.deliverDueReminders();

        verify(notificationService).sendReminderEmailBatch(List.of(firstReminder));
        assertEquals(ActionReminderStatus.SENT, firstReminder.getStatus());
        assertEquals(ActionReminderStatus.CANCELED, duplicateReminder.getStatus());
        assertEquals("Duplicate email reminder collapsed into a single delivery.", duplicateReminder.getFailureReason());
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

    @Test
    void getUnreadInAppRemindersKeepsLatestReminderPerActionAndCancelsObsoleteEntries() throws Exception {
        setField(actionReminderService, "reminderZoneId", "UTC");

        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = buildApplication(user);
        ApplicationAction action = buildPendingAction(LocalDate.now());
        action.setApplication(application);

        ActionReminder latestReminder = new ActionReminder();
        latestReminder.setId(UUID.randomUUID());
        latestReminder.setAction(action);
        latestReminder.setReminderType(ActionReminderType.SAME_DAY);
        latestReminder.setChannel(ActionReminderChannel.IN_APP);
        latestReminder.setStatus(ActionReminderStatus.SENT);
        latestReminder.setScheduledFor(Instant.now().minusSeconds(30));
        latestReminder.setSentAt(Instant.now().minusSeconds(30));
        latestReminder.setCreatedAt(Instant.now().minusSeconds(30));

        ActionReminder olderDuplicate = new ActionReminder();
        olderDuplicate.setId(UUID.randomUUID());
        olderDuplicate.setAction(action);
        olderDuplicate.setReminderType(ActionReminderType.SAME_DAY);
        olderDuplicate.setChannel(ActionReminderChannel.IN_APP);
        olderDuplicate.setStatus(ActionReminderStatus.SENT);
        olderDuplicate.setScheduledFor(Instant.now().minusSeconds(120));
        olderDuplicate.setSentAt(Instant.now().minusSeconds(120));
        olderDuplicate.setCreatedAt(Instant.now().minusSeconds(120));

        ApplicationAction invalidAction = buildPendingAction(LocalDate.now());
        invalidAction.setApplication(application);
        invalidAction.setStatus(ApplicationActionStatus.DONE);

        ActionReminder obsoleteReminder = new ActionReminder();
        obsoleteReminder.setId(UUID.randomUUID());
        obsoleteReminder.setAction(invalidAction);
        obsoleteReminder.setReminderType(ActionReminderType.SAME_DAY);
        obsoleteReminder.setChannel(ActionReminderChannel.IN_APP);
        obsoleteReminder.setStatus(ActionReminderStatus.SENT);
        obsoleteReminder.setScheduledFor(Instant.now().minusSeconds(60));
        obsoleteReminder.setSentAt(Instant.now().minusSeconds(60));
        obsoleteReminder.setCreatedAt(Instant.now().minusSeconds(60));

        when(reminderRepository.findAllByAction_Application_UserAndChannelAndStatusAndReadAtIsNullOrderBySentAtDescCreatedAtDesc(
                user,
                ActionReminderChannel.IN_APP,
                ActionReminderStatus.SENT
        )).thenReturn(List.of(latestReminder, obsoleteReminder, olderDuplicate));
        when(reminderRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = actionReminderService.getUnreadInAppReminders(user);

        assertEquals(1L, response.unreadCount());
        assertEquals(1, response.reminders().size());
        assertEquals(latestReminder.getId(), response.reminders().getFirst().id());
        assertEquals(ActionReminderStatus.SENT, latestReminder.getStatus());
        assertEquals(ActionReminderStatus.CANCELED, olderDuplicate.getStatus());
        assertEquals("A newer unread in-app reminder already exists for this action.", olderDuplicate.getFailureReason());
        assertEquals(ActionReminderStatus.CANCELED, obsoleteReminder.getStatus());
        assertEquals("Reminder is no longer valid for the current action state.", obsoleteReminder.getFailureReason());
        verify(reminderRepository).saveAll(any());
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

    private ActionReminder buildDueEmailReminder(ApplicationAction action) {
        ActionReminder reminder = new ActionReminder();
        reminder.setAction(action);
        reminder.setReminderType(ActionReminderType.SAME_DAY);
        reminder.setChannel(ActionReminderChannel.EMAIL);
        reminder.setStatus(ActionReminderStatus.PENDING);
        reminder.setScheduledFor(Instant.now().minusSeconds(60));
        return reminder;
    }

    private Application buildApplication(User user) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        user.setEmailVerified(true);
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

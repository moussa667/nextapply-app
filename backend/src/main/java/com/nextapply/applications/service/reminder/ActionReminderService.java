package com.nextapply.applications.service.reminder;

import com.nextapply.applications.dto.InAppReminderResponse;
import com.nextapply.applications.dto.InAppRemindersResponse;
import com.nextapply.applications.entity.ActionReminder;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ActionReminderChannel;
import com.nextapply.applications.enums.ActionReminderStatus;
import com.nextapply.applications.enums.ActionReminderType;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ActionReminderRepository;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ActionReminderService {

    private final ActionReminderRepository reminderRepository;
    private final ActionReminderNotificationService notificationService;

    @Value("${app.reminders.zone-id:UTC}")
    private String reminderZoneId;

    @Value("${app.reminders.day-before-hour:9}")
    private int dayBeforeHour;

    @Value("${app.reminders.same-day-hour:8}")
    private int sameDayHour;

    @Value("${app.reminders.overdue-hour:9}")
    private int overdueHour;

    @Transactional
    public void syncRemindersForAction(ApplicationAction action) {
        if (action == null) {
            return;
        }

        if (!isReminderEligible(action)) {
            cancelActiveReminders(action, "Action is not eligible for reminders.");
            return;
        }

        List<ReminderSchedule> desiredSchedules = buildDesiredSchedules(action);
        List<ActionReminder> existingReminders = new ArrayList<>(
                reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action)
        );
        Set<ActionReminder> retainedReminders = new HashSet<>();

        for (ReminderSchedule schedule : desiredSchedules) {
            ActionReminder deliveredReminder = findDeliveredReminder(existingReminders, schedule);
            if (deliveredReminder != null) {
                retainedReminders.add(deliveredReminder);
                continue;
            }

            ActionReminder reminder = findReusableReminder(existingReminders, schedule);
            if (reminder == null) {
                reminder = new ActionReminder();
                reminder.setAction(action);
                existingReminders.add(reminder);
            }

            reminder.setReminderType(schedule.reminderType());
            reminder.setChannel(schedule.channel());
            reminder.setScheduledFor(schedule.scheduledFor());
            reminder.setStatus(ActionReminderStatus.PENDING);
            reminder.setSentAt(null);
            reminder.setReadAt(null);
            reminder.setFailureReason(null);
            retainedReminders.add(reminder);
        }

        for (ActionReminder reminder : existingReminders) {
            if (retainedReminders.contains(reminder)) {
                continue;
            }

            if (canBeCanceled(reminder)) {
                cancelReminder(reminder, "Reminder is obsolete for the current action state.");
            }
        }

        reminderRepository.saveAll(existingReminders);
    }

    @Transactional
    public void cancelActiveReminders(ApplicationAction action, String reason) {
        if (action == null) {
            return;
        }

        List<ActionReminder> reminders = reminderRepository.findAllByActionOrderByScheduledForAscCreatedAtAsc(action);
        reminders.stream()
                .filter(this::canBeCanceled)
                .forEach(reminder -> cancelReminder(reminder, reason));
    }

    @Transactional
    public void deliverDueReminders() {
        List<ActionReminder> dueReminders = reminderRepository
                .findTop100ByStatusInAndScheduledForLessThanEqualOrderByScheduledForAscCreatedAtAsc(
                        EnumSet.of(ActionReminderStatus.PENDING, ActionReminderStatus.FAILED),
                        Instant.now()
                );

        dueReminders.forEach(this::deliverReminderSafely);
    }

    @Transactional(readOnly = true)
    public InAppRemindersResponse getUnreadInAppReminders(User currentUser) {
        long unreadCount = reminderRepository.countByAction_Application_UserAndChannelAndStatusAndReadAtIsNull(
                currentUser,
                ActionReminderChannel.IN_APP,
                ActionReminderStatus.SENT
        );

        List<InAppReminderResponse> reminders = reminderRepository
                .findTop20ByAction_Application_UserAndChannelAndStatusAndReadAtIsNullOrderBySentAtDescCreatedAtDesc(
                        currentUser,
                        ActionReminderChannel.IN_APP,
                        ActionReminderStatus.SENT
                )
                .stream()
                .map(InAppReminderResponse::from)
                .toList();

        return new InAppRemindersResponse(unreadCount, reminders);
    }

    @Transactional
    public InAppReminderResponse markInAppReminderRead(User currentUser, UUID reminderId) {
        ActionReminder reminder = reminderRepository.findByIdAndAction_Application_User(reminderId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reminder not found"));

        if (reminder.getChannel() != ActionReminderChannel.IN_APP) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only in-app reminders can be marked as read");
        }

        if (reminder.getStatus() != ActionReminderStatus.SENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only delivered reminders can be marked as read");
        }

        if (reminder.getReadAt() == null) {
            reminder.setReadAt(Instant.now());
        }

        return InAppReminderResponse.from(reminder);
    }

    private void deliverReminderSafely(ActionReminder reminder) {
        ApplicationAction action = reminder.getAction();

        if (!isReminderEligible(action) || !isReminderStillRelevant(reminder)) {
            cancelActiveReminders(action, "Action is no longer valid for reminder delivery.");
            return;
        }

        try {
            if (reminder.getChannel() == ActionReminderChannel.EMAIL) {
                notificationService.sendReminderEmail(reminder);
            }

            reminder.setStatus(ActionReminderStatus.SENT);
            reminder.setSentAt(Instant.now());
            reminder.setFailureReason(null);
        } catch (RuntimeException exception) {
            reminder.setStatus(ActionReminderStatus.FAILED);
            reminder.setFailureReason(trimToNull(exception.getMessage()));
        }
    }

    private List<ReminderSchedule> buildDesiredSchedules(ApplicationAction action) {
        LocalDate recommendedFor = action.getRecommendedFor();
        LocalDate today = LocalDate.now(resolveZoneId());
        List<ReminderSchedule> schedules = new ArrayList<>();

        if (recommendedFor.isAfter(today)) {
            schedules.add(new ReminderSchedule(
                    ActionReminderType.DAY_BEFORE,
                    ActionReminderChannel.EMAIL,
                    toInstant(recommendedFor.minusDays(1), dayBeforeHour)
            ));
        } else {
            schedules.add(new ReminderSchedule(
                    ActionReminderType.SAME_DAY,
                    ActionReminderChannel.EMAIL,
                    toInstant(recommendedFor, sameDayHour)
            ));
        }

        schedules.add(new ReminderSchedule(
                ActionReminderType.SAME_DAY,
                ActionReminderChannel.IN_APP,
                toInstant(recommendedFor, sameDayHour)
        ));
        schedules.add(new ReminderSchedule(
                ActionReminderType.OVERDUE_NUDGE,
                ActionReminderChannel.IN_APP,
                toInstant(recommendedFor.plusDays(1), overdueHour)
        ));

        return schedules;
    }

    private ActionReminder findReusableReminder(List<ActionReminder> existingReminders, ReminderSchedule schedule) {
        return existingReminders.stream()
                .filter(reminder -> reminder.getReminderType() == schedule.reminderType())
                .filter(reminder -> reminder.getChannel() == schedule.channel())
                .filter(reminder -> reminder.getStatus() == ActionReminderStatus.PENDING
                        || reminder.getStatus() == ActionReminderStatus.FAILED
                        || reminder.getStatus() == ActionReminderStatus.CANCELED)
                .findFirst()
                .orElse(null);
    }

    private ActionReminder findDeliveredReminder(List<ActionReminder> existingReminders, ReminderSchedule schedule) {
        return existingReminders.stream()
                .filter(reminder -> reminder.getReminderType() == schedule.reminderType())
                .filter(reminder -> reminder.getChannel() == schedule.channel())
                .filter(reminder -> reminder.getStatus() == ActionReminderStatus.SENT)
                .filter(reminder -> reminder.getScheduledFor() != null)
                .filter(reminder -> reminder.getScheduledFor().equals(schedule.scheduledFor()))
                .findFirst()
                .orElse(null);
    }

    private boolean isReminderEligible(ApplicationAction action) {
        if (action == null) {
            return false;
        }

        Application application = action.getApplication();
        if (application == null) {
            return false;
        }

        return action.getStatus() == ApplicationActionStatus.PENDING
                && action.getRecommendedFor() != null
                && !application.isArchived()
                && !application.isDoNotFollowUp();
    }

    private boolean isReminderStillRelevant(ActionReminder reminder) {
        LocalDate today = LocalDate.now(resolveZoneId());
        LocalDate recommendedFor = reminder.getAction().getRecommendedFor();

        return switch (reminder.getReminderType()) {
            case DAY_BEFORE -> today.isEqual(recommendedFor.minusDays(1));
            case SAME_DAY -> today.isEqual(recommendedFor);
            case OVERDUE_NUDGE -> !today.isBefore(recommendedFor.plusDays(1));
        };
    }

    private boolean canBeCanceled(ActionReminder reminder) {
        return reminder.getStatus() == ActionReminderStatus.PENDING
                || reminder.getStatus() == ActionReminderStatus.FAILED
                || (
                reminder.getChannel() == ActionReminderChannel.IN_APP
                        && reminder.getStatus() == ActionReminderStatus.SENT
                        && reminder.getReadAt() == null
        );
    }

    private void cancelReminder(ActionReminder reminder, String reason) {
        reminder.setStatus(ActionReminderStatus.CANCELED);
        reminder.setFailureReason(trimToNull(reason));
    }

    private Instant toInstant(LocalDate date, int hour) {
        return date.atTime(clampHour(hour), 0)
                .atZone(resolveZoneId())
                .toInstant();
    }

    private int clampHour(int hour) {
        return Math.min(23, Math.max(0, hour));
    }

    private ZoneId resolveZoneId() {
        return ZoneId.of(reminderZoneId);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private record ReminderSchedule(
            ActionReminderType reminderType,
            ActionReminderChannel channel,
            Instant scheduledFor
    ) {
    }
}

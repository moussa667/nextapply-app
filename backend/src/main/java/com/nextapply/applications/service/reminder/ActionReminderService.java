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
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

        Map<EmailReminderBatchKey, List<ActionReminder>> emailBatches = new LinkedHashMap<>();

        for (ActionReminder reminder : dueReminders) {
            ApplicationAction action = reminder.getAction();

            if (!isReminderEligible(action) || !isReminderStillRelevant(reminder)) {
                cancelActiveReminders(action, "Action is no longer valid for reminder delivery.");
                continue;
            }

            if (reminder.getChannel() == ActionReminderChannel.EMAIL) {
                if (!isVerifiedEmailDestination(reminder)) {
                    markReminderAsFailed(reminder, "User email address is not verified.");
                    continue;
                }

                emailBatches.computeIfAbsent(EmailReminderBatchKey.from(reminder), ignored -> new ArrayList<>())
                        .add(reminder);
                continue;
            }

            deliverSingleReminder(reminder);
        }

        emailBatches.values().forEach(this::deliverEmailBatchSafely);
    }

    @Transactional
    public InAppRemindersResponse getUnreadInAppReminders(User currentUser) {
        List<ActionReminder> unreadReminders = new ArrayList<>(
                reminderRepository.findAllByAction_Application_UserAndChannelAndStatusAndReadAtIsNullOrderBySentAtDescCreatedAtDesc(
                        currentUser,
                        ActionReminderChannel.IN_APP,
                        ActionReminderStatus.SENT
                )
        );
        List<ActionReminder> visibleReminders = sanitizeVisibleUnreadInAppReminders(unreadReminders);

        if (unreadReminders.stream().anyMatch(reminder -> reminder.getStatus() == ActionReminderStatus.CANCELED)) {
            reminderRepository.saveAll(unreadReminders);
        }

        List<InAppReminderResponse> reminders = visibleReminders.stream()
                .limit(20)
                .map(InAppReminderResponse::from)
                .toList();

        return new InAppRemindersResponse(visibleReminders.size(), reminders);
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

    private void deliverSingleReminder(ActionReminder reminder) {
        try {
            reminder.setStatus(ActionReminderStatus.SENT);
            reminder.setSentAt(Instant.now());
            reminder.setFailureReason(null);
            stampReminderDelivery(reminder);
        } catch (RuntimeException exception) {
            markReminderAsFailed(reminder, exception.getMessage());
        }
    }

    private void deliverEmailBatchSafely(List<ActionReminder> reminders) {
        List<ActionReminder> uniqueReminders = collapseDuplicateActionReminders(reminders);
        if (uniqueReminders.isEmpty()) {
            return;
        }

        ActionReminder leadReminder = uniqueReminders.getFirst();
        User user = leadReminder.getAction().getApplication().getUser();
        ActionReminderType reminderType = leadReminder.getReminderType();

        if (hasSentEmailReminderToday(user, reminderType)) {
            uniqueReminders.forEach(reminder ->
                    cancelReminder(reminder, "An email reminder with this subject was already sent today."));
            return;
        }

        try {
            notificationService.sendReminderEmailBatch(uniqueReminders);

            Instant sentAt = Instant.now();
            uniqueReminders.forEach(reminder -> {
                reminder.setStatus(ActionReminderStatus.SENT);
                reminder.setSentAt(sentAt);
                reminder.setFailureReason(null);
                stampReminderDelivery(reminder);
            });
        } catch (RuntimeException exception) {
            uniqueReminders.forEach(reminder -> markReminderAsFailed(reminder, exception.getMessage()));
        }
    }

    private List<ActionReminder> collapseDuplicateActionReminders(List<ActionReminder> reminders) {
        Map<UUID, ActionReminder> uniqueByActionId = new LinkedHashMap<>();

        reminders.stream()
                .sorted(Comparator
                        .comparing(ActionReminder::getScheduledFor, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ActionReminder::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(reminder -> {
                    UUID actionId = reminder.getAction().getId();
                    if (uniqueByActionId.containsKey(actionId)) {
                        cancelReminder(reminder, "Duplicate email reminder collapsed into a single delivery.");
                        return;
                    }

                    uniqueByActionId.put(actionId, reminder);
                });

        return new ArrayList<>(uniqueByActionId.values());
    }

    private boolean hasSentEmailReminderToday(User user, ActionReminderType reminderType) {
        LocalDate today = LocalDate.now(resolveZoneId());
        Instant startOfDay = today.atStartOfDay(resolveZoneId()).toInstant();
        Instant endOfDay = today.plusDays(1).atStartOfDay(resolveZoneId()).toInstant();

        return reminderRepository
                .existsByAction_Application_UserAndChannelAndReminderTypeAndStatusAndSentAtGreaterThanEqualAndSentAtLessThan(
                        user,
                        ActionReminderChannel.EMAIL,
                        reminderType,
                        ActionReminderStatus.SENT,
                        startOfDay,
                        endOfDay
                );
    }

    private List<ReminderSchedule> buildDesiredSchedules(ApplicationAction action) {
        LocalDate targetDate = action.getTargetDate() == null ? action.getRecommendedFor() : action.getTargetDate();
        LocalDate finalReminderDate = action.getRecommendedUntil() == null
                ? targetDate
                : action.getRecommendedUntil();
        LocalDate today = LocalDate.now(resolveZoneId());
        List<ReminderSchedule> schedules = new ArrayList<>();

        if (targetDate == null) {
            return schedules;
        }

        switch (action.getReminderMode()) {
            case NORMAL -> addNormalSchedules(schedules, targetDate, today, true);
            case REINFORCED -> {
                addNormalSchedules(schedules, targetDate, today, true);
                schedules.add(new ReminderSchedule(
                        ActionReminderType.OVERDUE_NUDGE,
                        ActionReminderChannel.IN_APP,
                        toInstant(finalReminderDate, overdueHour)
                ));
            }
            case IN_APP_ONLY -> addNormalSchedules(schedules, targetDate, today, false);
        }

        return schedules;
    }

    private void addNormalSchedules(
            List<ReminderSchedule> schedules,
            LocalDate targetDate,
            LocalDate today,
            boolean includeEmail
    ) {
        if (includeEmail) {
            schedules.add(new ReminderSchedule(
                    ActionReminderType.SAME_DAY,
                    ActionReminderChannel.EMAIL,
                    toInstant(targetDate, sameDayHour)
            ));
        }

        schedules.add(new ReminderSchedule(
                ActionReminderType.SAME_DAY,
                ActionReminderChannel.IN_APP,
                toInstant(targetDate, sameDayHour)
        ));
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
                && (action.getTargetDate() != null || action.getRecommendedFor() != null)
                && !application.isArchived()
                && !application.isDoNotFollowUp();
    }

    private boolean isReminderStillRelevant(ActionReminder reminder) {
        LocalDate today = LocalDate.now(resolveZoneId());
        LocalDate targetDate = reminder.getAction().getTargetDate() == null
                ? reminder.getAction().getRecommendedFor()
                : reminder.getAction().getTargetDate();
        LocalDate finalReminderDate = reminder.getAction().getRecommendedUntil() == null
                ? targetDate
                : reminder.getAction().getRecommendedUntil();

        if (targetDate == null) {
            return false;
        }

        return switch (reminder.getReminderType()) {
            case DAY_BEFORE -> today.isEqual(targetDate.minusDays(1));
            case SAME_DAY -> today.isEqual(targetDate);
            case OVERDUE_NUDGE -> finalReminderDate != null && !today.isBefore(finalReminderDate);
        };
    }

    private boolean isVerifiedEmailDestination(ActionReminder reminder) {
        User user = reminder.getAction().getApplication().getUser();
        return user != null && user.isEmailVerified();
    }

    private List<ActionReminder> sanitizeVisibleUnreadInAppReminders(List<ActionReminder> unreadReminders) {
        List<ActionReminder> validReminders = unreadReminders.stream()
                .filter(reminder -> {
                    boolean valid = isReminderEligible(reminder.getAction()) && isReminderStillRelevant(reminder);
                    if (!valid) {
                        cancelReminder(reminder, "Reminder is no longer valid for the current action state.");
                    }
                    return valid;
                })
                .toList();

        Map<UUID, ActionReminder> latestReminderByAction = new LinkedHashMap<>();

        validReminders.stream()
                .sorted(latestUnreadInAppReminderOrder())
                .forEach(reminder -> {
                    UUID actionId = reminder.getAction().getId();
                    if (latestReminderByAction.containsKey(actionId)) {
                        cancelReminder(reminder, "A newer unread in-app reminder already exists for this action.");
                        return;
                    }

                    latestReminderByAction.put(actionId, reminder);
                });

        return new ArrayList<>(latestReminderByAction.values());
    }

    private Comparator<ActionReminder> latestUnreadInAppReminderOrder() {
        return Comparator
                .comparing(ActionReminder::getSentAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ActionReminder::getScheduledFor, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(ActionReminder::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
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

    private void markReminderAsFailed(ActionReminder reminder, String reason) {
        reminder.setStatus(ActionReminderStatus.FAILED);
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

    private void stampReminderDelivery(ActionReminder reminder) {
        ApplicationAction action = reminder.getAction();
        if (action == null) {
            return;
        }

        if (reminder.getReminderType() == ActionReminderType.DAY_BEFORE
                || reminder.getReminderType() == ActionReminderType.SAME_DAY) {
            action.setPrimaryReminderSentAt(reminder.getSentAt());
            return;
        }

        action.setFinalReminderSentAt(reminder.getSentAt());
    }

    private record ReminderSchedule(
            ActionReminderType reminderType,
            ActionReminderChannel channel,
            Instant scheduledFor
    ) {
    }

    private record EmailReminderBatchKey(
            UUID userId,
            ActionReminderType reminderType
    ) {
        private static EmailReminderBatchKey from(ActionReminder reminder) {
            return new EmailReminderBatchKey(
                    reminder.getAction().getApplication().getUser().getId(),
                    reminder.getReminderType()
            );
        }
    }
}

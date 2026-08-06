package com.nextapply.applications.service.reminder;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ActionReminderScheduler {

    private final ActionReminderService actionReminderService;

    @Scheduled(fixedDelayString = "${app.reminders.scheduler-fixed-delay-ms:300000}")
    public void processDueReminders() {
        actionReminderService.deliverDueReminders();
    }
}

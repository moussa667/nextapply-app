package com.nextapply.applications.controller;

import com.nextapply.applications.dto.InAppReminderResponse;
import com.nextapply.applications.dto.InAppRemindersResponse;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.reminder.ReminderQueryService;
import com.nextapply.users.entity.User;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reminders")
@RequiredArgsConstructor
public class ReminderController {

    private final ActionReminderService actionReminderService;
    private final ReminderQueryService reminderQueryService;

    @GetMapping("/in-app")
    public InAppRemindersResponse getUnreadInAppReminders(@AuthenticationPrincipal User currentUser) {
        return reminderQueryService.getUnreadInAppReminders(currentUser);
    }

    @PatchMapping("/{reminderId}/read")
    public InAppReminderResponse markInAppReminderRead(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID reminderId
    ) {
        return actionReminderService.markInAppReminderRead(currentUser, reminderId);
    }
}

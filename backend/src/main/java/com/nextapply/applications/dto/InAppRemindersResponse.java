package com.nextapply.applications.dto;

import java.util.List;

public record InAppRemindersResponse(
        long unreadCount,
        List<InAppReminderResponse> reminders
) {
}

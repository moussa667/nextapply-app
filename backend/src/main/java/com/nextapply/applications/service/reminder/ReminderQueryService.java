package com.nextapply.applications.service.reminder;

import com.nextapply.applications.dto.InAppRemindersResponse;
import com.nextapply.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReminderQueryService {

    private final ActionReminderService actionReminderService;

    @Transactional
    public InAppRemindersResponse getUnreadInAppReminders(User currentUser) {
        return actionReminderService.getUnreadInAppReminders(currentUser);
    }
}

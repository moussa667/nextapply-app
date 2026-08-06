package com.nextapply.applications.service.reminder;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.InAppRemindersResponse;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReminderQueryServiceTest {

    @Mock
    private ActionReminderService actionReminderService;

    @InjectMocks
    private ReminderQueryService reminderQueryService;

    @Test
    void getUnreadInAppRemindersDelegatesToReminderService() {
        User currentUser = new User();
        currentUser.setId(UUID.randomUUID());

        InAppRemindersResponse expectedResponse = new InAppRemindersResponse(1, List.of());
        when(actionReminderService.getUnreadInAppReminders(currentUser)).thenReturn(expectedResponse);

        InAppRemindersResponse response = reminderQueryService.getUnreadInAppReminders(currentUser);

        verify(actionReminderService).getUnreadInAppReminders(currentUser);
        assertSame(expectedResponse, response);
    }
}

package com.nextapply.applications.service.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.users.entity.User;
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
    private FollowUpContinuationService followUpContinuationService;

    @Mock
    private ActionSyncService actionSyncService;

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
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(followUpContinuationService.ensureFollowUp2(application)).thenReturn(Optional.empty());

        ApplicationActionResponse response = actionLifecycleService.markDone(user, action.getId(), "Email sent");

        assertEquals(ApplicationActionStatus.DONE, action.getStatus());
        assertNotNull(action.getCompletedAt());
        assertTrue(action.getReasoningSummary().contains("Completion note: Email sent"));
        assertEquals(ApplicationActionStatus.DONE, response.status());
        verify(followUpContinuationService).ensureFollowUp2(application);
        verify(actionSyncService).syncApplication(application);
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
}

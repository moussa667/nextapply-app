package com.nextapply.applications.service.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActionQueryServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private ActionSyncService actionSyncService;

    @InjectMocks
    private ActionQueryService actionQueryService;

    @Test
    void getApplicationActionsUsesSameOrderingAsRecommendationPriority() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);

        ApplicationAction nudge = action(
                application,
                ApplicationActionType.NUDGE,
                LocalDate.of(2026, 7, 20),
                Instant.parse("2026-07-18T09:00:00Z")
        );
        ApplicationAction followUp1 = action(
                application,
                ApplicationActionType.FOLLOW_UP_1,
                LocalDate.of(2026, 7, 20),
                Instant.parse("2026-07-18T10:00:00Z")
        );
        ApplicationAction followUp2 = action(
                application,
                ApplicationActionType.FOLLOW_UP_2,
                LocalDate.of(2026, 7, 20),
                Instant.parse("2026-07-18T11:00:00Z")
        );

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(nudge, followUp2, followUp1));

        List<ApplicationActionResponse> actions = actionQueryService.getApplicationActions(user, application.getId());

        assertEquals(
                List.of(ApplicationActionType.FOLLOW_UP_1, ApplicationActionType.FOLLOW_UP_2, ApplicationActionType.NUDGE),
                actions.stream().map(ApplicationActionResponse::actionType).toList()
        );
        verify(actionSyncService).syncApplication(application);
    }

    private ApplicationAction action(
            Application application,
            ApplicationActionType actionType,
            LocalDate recommendedFor,
            Instant createdAt
    ) {
        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(actionType);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(recommendedFor);
        action.setCreatedAt(createdAt);
        action.setUpdatedAt(createdAt);
        return action;
    }
}


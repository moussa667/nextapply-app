package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.action.ActionTimingStatusResolver;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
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
class RecommendationQueryServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ActionSyncService actionSyncService;

    @Mock
    private FollowUpFeasibilityService followUpFeasibilityService;

    @Mock
    private ActionQueryService actionQueryService;

    @Mock
    private ApplicationActionPlanningService planningService;

    @Mock
    private ActionTimingStatusResolver timingStatusResolver;

    @InjectMocks
    private RecommendationQueryService recommendationQueryService;

    @Test
    void getCurrentRecommendationSyncsActionsBeforeReadingRecommendation() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);

        ApplicationAction nudge = action(
                application,
                ApplicationActionType.NUDGE,
                LocalDate.now(),
                Instant.parse("2026-07-18T09:00:00Z")
        );
        ApplicationAction followUp1 = action(
                application,
                ApplicationActionType.FOLLOW_UP_1,
                LocalDate.now(),
                Instant.parse("2026-07-18T10:00:00Z")
        );

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(planningService.findBlockingReasonKey(application)).thenReturn(Optional.empty());
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.DIRECT_EMAIL,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                false,
                true,
                true,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                List.of()
        ));
        when(actionQueryService.loadSortedActions(application)).thenReturn(List.of(followUp1, nudge));
        when(timingStatusResolver.resolve(followUp1, LocalDate.now()))
                .thenReturn(com.nextapply.applications.enums.ApplicationActionTimingStatus.DUE_TODAY);
        when(timingStatusResolver.resolve(nudge, LocalDate.now()))
                .thenReturn(com.nextapply.applications.enums.ApplicationActionTimingStatus.WITHIN_WINDOW);

        ApplicationRecommendationResponse recommendation =
                recommendationQueryService.getCurrentRecommendation(user, application.getId());

        assertEquals(ApplicationActionType.FOLLOW_UP_1, recommendation.recommendedActionType());
        assertEquals(RecommendationKind.FORMAL_FOLLOW_UP, recommendation.recommendationKind());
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
        action.setChannel(ApplicationActionChannel.EMAIL);
        action.setCreatedAt(createdAt);
        return action;
    }

    @Test
    void getCurrentRecommendationReturnsFindContactFirstWhenNoPendingActionExists() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(planningService.findBlockingReasonKey(application)).thenReturn(Optional.empty());
        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.LINKEDIN_EASY_APPLY,
                FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                List.of()
        ));
        when(actionQueryService.loadSortedActions(application)).thenReturn(List.of());

        ApplicationRecommendationResponse recommendation =
                recommendationQueryService.getCurrentRecommendation(user, application.getId());

        assertEquals(RecommendationKind.CONTACT_PREP, recommendation.recommendationKind());
        assertEquals(FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL, recommendation.followUpFeasibility());
    }
}

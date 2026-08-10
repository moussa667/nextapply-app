package com.nextapply.applications.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationActionPlanResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.enums.SuggestedMessageApproach;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.recommendation.RecommendationQueryService;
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
class ApplicationActionPlanQueryServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ActionSyncService actionSyncService;

    @Mock
    private ActionQueryService actionQueryService;

    @Mock
    private RecommendationQueryService recommendationQueryService;

    @InjectMocks
    private ApplicationActionPlanQueryService applicationActionPlanQueryService;

    @Test
    void getActionPlanSyncsOnceAndReturnsActionsAndRecommendationFromSameSnapshot() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);

        ApplicationAction action = new ApplicationAction();
        action.setId(UUID.randomUUID());
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_1);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(LocalDate.of(2026, 7, 21));
        action.setCreatedAt(Instant.parse("2026-07-20T09:00:00Z"));
        action.setUpdatedAt(Instant.parse("2026-07-20T09:00:00Z"));

        ApplicationRecommendationResponse recommendation = new ApplicationRecommendationResponse(
                RecommendationKind.FORMAL_FOLLOW_UP,
                ApplicationActionType.FOLLOW_UP_1,
                LocalDate.of(2026, 7, 21),
                null,
                null,
                null,
                null,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                "appDetail.recommendation.reason.formalFollowUp",
                "Formal follow-up scheduled.",
                false,
                null,
                "appDetail.recommendation.title.formalFollowUp",
                List.of("appDetail.recommendation.steps.formal.channelCredible"),
                null,
                SuggestedMessageApproach.FOLLOW_UP_EMAIL,
                ApplicationActionTimingStatus.DUE_TODAY,
                true,
                true,
                null,
                null,
                "adaptive-follow-up-v1"
        );

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(Optional.of(application));
        when(actionQueryService.loadSortedActions(application)).thenReturn(List.of(action));
        when(recommendationQueryService.buildCurrentRecommendation(
                application,
                List.of(action),
                LocalDate.now()
        )).thenReturn(recommendation);

        ApplicationActionPlanResponse response =
                applicationActionPlanQueryService.getActionPlan(user, application.getId());

        assertEquals(1, response.actions().size());
        assertEquals(ApplicationActionType.FOLLOW_UP_1, response.actions().getFirst().actionType());
        assertEquals(RecommendationKind.FORMAL_FOLLOW_UP, response.recommendation().recommendationKind());
        verify(actionSyncService).syncApplication(application);
    }
}

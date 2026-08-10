package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FollowUpPolicyServiceTest {

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private com.nextapply.applications.service.action.ApplicationActionPlanningService planningService;

    @InjectMocks
    private FollowUpPolicyService followUpPolicyService;

    @Test
    void findBlockingReasonDelegatesToPlanningService() {
        Application application = new Application();
        when(planningService.findBlockingReasonKey(application))
                .thenReturn(Optional.of("appDetail.recommendation.blocking.doNotFollowUp"));

        Optional<String> blockingReason = followUpPolicyService.findBlockingReason(application);

        assertTrue(blockingReason.isPresent());
        assertEquals("appDetail.recommendation.blocking.doNotFollowUp", blockingReason.orElseThrow());
    }

    @Test
    void findNextFormalFollowUpReturnsFirstPendingFormalAction() {
        Application application = new Application();

        ApplicationAction pendingPortalCheck = new ApplicationAction();
        pendingPortalCheck.setActionType(ApplicationActionType.CHECK_PORTAL_STATUS);
        pendingPortalCheck.setStatus(ApplicationActionStatus.PENDING);
        pendingPortalCheck.setRecommendedFor(LocalDate.of(2026, 8, 18));

        ApplicationAction pendingFollowUp = new ApplicationAction();
        pendingFollowUp.setActionType(ApplicationActionType.FOLLOW_UP_1);
        pendingFollowUp.setStatus(ApplicationActionStatus.PENDING);
        pendingFollowUp.setRecommendedFor(LocalDate.of(2026, 8, 19));
        pendingFollowUp.setChannel(ApplicationActionChannel.EMAIL);

        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(pendingPortalCheck, pendingFollowUp));

        ActionRecommendationCandidate candidate = followUpPolicyService.findNextFormalFollowUp(application).orElseThrow();

        assertEquals(ApplicationActionType.FOLLOW_UP_1, candidate.actionType());
        assertEquals(LocalDate.of(2026, 8, 19), candidate.recommendedFor());
        assertEquals(ApplicationActionChannel.EMAIL, candidate.channel());
        verify(planningService).reconcile(application);
    }

    @Test
    void findNextFormalFollowUpReturnsEmptyWhenNoPendingFormalActionExists() {
        Application application = new Application();
        ApplicationAction pendingPortalCheck = new ApplicationAction();
        pendingPortalCheck.setActionType(ApplicationActionType.CHECK_PORTAL_STATUS);
        pendingPortalCheck.setStatus(ApplicationActionStatus.PENDING);
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(pendingPortalCheck));

        Optional<ActionRecommendationCandidate> candidate = followUpPolicyService.findNextFormalFollowUp(application);

        assertTrue(candidate.isEmpty());
        verify(planningService).reconcile(application);
    }
}

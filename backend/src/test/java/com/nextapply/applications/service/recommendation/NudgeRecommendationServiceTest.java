package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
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
class NudgeRecommendationServiceTest {

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private com.nextapply.applications.service.action.ApplicationActionPlanningService planningService;

    @InjectMocks
    private NudgeRecommendationService nudgeRecommendationService;

    @Test
    void recommendNudgeReturnsFirstPendingNudgeAfterReconcile() {
        Application application = new Application();

        ApplicationContact contact = new ApplicationContact();
        contact.setLinkedinUrl("https://linkedin.com/in/test");

        ApplicationAction pendingNudge = new ApplicationAction();
        pendingNudge.setActionType(ApplicationActionType.NUDGE);
        pendingNudge.setStatus(ApplicationActionStatus.PENDING);
        pendingNudge.setRecommendedFor(LocalDate.now());
        pendingNudge.setReasoningSummary("Existing pending nudge");
        pendingNudge.setChannel(ApplicationActionChannel.LINKEDIN);
        pendingNudge.setTargetContact(contact);

        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(pendingNudge));

        Optional<ActionRecommendationCandidate> candidate = nudgeRecommendationService.recommendNudge(application, null);

        assertTrue(candidate.isPresent());
        assertEquals(ApplicationActionType.NUDGE, candidate.get().actionType());
        assertEquals(LocalDate.now(), candidate.get().recommendedFor());
        assertEquals(ApplicationActionChannel.LINKEDIN, candidate.get().channel());
        assertEquals(contact, candidate.get().targetContact());
        assertEquals("Existing pending nudge", candidate.get().reasoningSummary());
        verify(planningService).reconcile(application);
    }

    @Test
    void recommendNudgeReturnsEmptyWhenNoPendingNudgeExists() {
        Application application = new Application();
        ApplicationAction pendingPortalCheck = new ApplicationAction();
        pendingPortalCheck.setActionType(ApplicationActionType.CHECK_PORTAL_STATUS);
        pendingPortalCheck.setStatus(ApplicationActionStatus.PENDING);

        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(pendingPortalCheck));

        Optional<ActionRecommendationCandidate> candidate = nudgeRecommendationService.recommendNudge(application, null);
        assertTrue(candidate.isEmpty());
        verify(planningService).reconcile(application);
    }
}

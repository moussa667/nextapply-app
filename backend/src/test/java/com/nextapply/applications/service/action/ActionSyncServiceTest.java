package com.nextapply.applications.service.action;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.recommendation.FollowUpPolicyService;
import com.nextapply.applications.service.recommendation.NudgeRecommendationService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ActionSyncServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private FollowUpPolicyService followUpPolicyService;

    @Mock
    private NudgeRecommendationService nudgeRecommendationService;

    @Mock
    private FollowUpContinuationService followUpContinuationService;

    @Mock
    private FutureActionCancellationService futureActionCancellationService;

    @Mock
    private ActionReminderService actionReminderService;

    @InjectMocks
    private ActionSyncService actionSyncService;

    @Test
    void blockedApplicationCancelsPendingActionsInsteadOfGeneratingNewOnes() {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setDoNotFollowUp(true);

        when(applicationRepository.findByIdForUpdate(application.getId())).thenReturn(Optional.of(application));
        when(followUpPolicyService.findBlockingReason(application)).thenReturn(Optional.of("Application is blocked"));

        actionSyncService.syncApplication(application);

        verify(futureActionCancellationService).cancelPendingActions(application, "Application is blocked");
        verify(nudgeRecommendationService, never()).recommendNudge(application, null);
        verify(followUpContinuationService, never()).ensureFollowUp2(application);
    }
}

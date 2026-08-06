package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.recommendation.ActionRecommendationCandidate;
import com.nextapply.applications.service.recommendation.FollowUpPolicyService;
import com.nextapply.applications.service.recommendation.NudgeRecommendationService;
import com.nextapply.users.entity.User;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActionSyncService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final FollowUpPolicyService followUpPolicyService;
    private final NudgeRecommendationService nudgeRecommendationService;
    private final FollowUpContinuationService followUpContinuationService;
    private final FutureActionCancellationService futureActionCancellationService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public void syncActiveApplications(User currentUser) {
        applicationRepository.findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(currentUser, false)
                .forEach(this::syncApplication);
    }

    @Transactional
    public void syncApplication(Application application) {
        if (application == null || application.getId() == null) {
            return;
        }

        Application lockedApplication = applicationRepository.findByIdForUpdate(application.getId())
                .orElse(application);

        Optional<String> blockingReason = followUpPolicyService.findBlockingReason(lockedApplication);
        if (blockingReason.isPresent()) {
            futureActionCancellationService.cancelPendingActions(lockedApplication, blockingReason.get());
            return;
        }

        Optional<ActionRecommendationCandidate> formalCandidate = followUpPolicyService.findNextFormalFollowUp(
                lockedApplication
        );
        Optional<ActionRecommendationCandidate> nudgeCandidate = nudgeRecommendationService.recommendNudge(
                lockedApplication,
                formalCandidate.map(ActionRecommendationCandidate::recommendedFor).orElse(null)
        );

        reconcileFormalFollowUps(lockedApplication, formalCandidate);
        reconcileNudge(lockedApplication, nudgeCandidate);
    }

    private void reconcileFormalFollowUps(
            Application application,
            Optional<ActionRecommendationCandidate> formalCandidate
    ) {
        if (formalCandidate.isPresent() && formalCandidate.get().actionType() == ApplicationActionType.FOLLOW_UP_1) {
            upsertPendingAction(application, formalCandidate.get());
            futureActionCancellationService.cancelPendingActionsByType(
                    application,
                    ApplicationActionType.FOLLOW_UP_2,
                    "FOLLOW_UP_2 is not currently eligible."
            );
            return;
        }

        futureActionCancellationService.cancelPendingActionsByType(
                application,
                ApplicationActionType.FOLLOW_UP_1,
                "FOLLOW_UP_1 is not currently eligible."
        );

        if (formalCandidate.isPresent() && formalCandidate.get().actionType() == ApplicationActionType.FOLLOW_UP_2) {
            followUpContinuationService.ensureFollowUp2(application);
            return;
        }

        futureActionCancellationService.cancelPendingActionsByType(
                application,
                ApplicationActionType.FOLLOW_UP_2,
                "FOLLOW_UP_2 is not currently eligible."
        );
    }

    private void reconcileNudge(
            Application application,
            Optional<ActionRecommendationCandidate> nudgeCandidate
    ) {
        if (nudgeCandidate.isPresent()) {
            upsertPendingAction(application, nudgeCandidate.get());
            return;
        }

        futureActionCancellationService.cancelPendingActionsByType(
                application,
                ApplicationActionType.NUDGE,
                "NUDGE is not currently eligible."
        );
    }

    private ApplicationAction upsertPendingAction(
            Application application,
            ActionRecommendationCandidate candidate
    ) {
        List<ApplicationAction> pendingActions = actionRepository
                .findAllByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        candidate.actionType(),
                        ApplicationActionStatus.PENDING
                );

        ApplicationAction action = pendingActions.isEmpty() ? new ApplicationAction() : pendingActions.getFirst();
        action.setApplication(application);
        action.setActionType(candidate.actionType());
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(candidate.recommendedFor());
        action.setChannel(candidate.channel());
        action.setTargetContact(candidate.targetContact());
        action.setReasoningSummary(candidate.reasoningSummary());
        action.setCompletedAt(null);
        action.setSkippedAt(null);
        action.setCanceledAt(null);
        action.setCanceledByRule(false);
        action.setUsedMessageTemplateId(null);
        action.setMessageSubjectSnapshot(null);
        action.setMessageBodySnapshot(null);

        ApplicationAction savedAction = actionRepository.saveAndFlush(action);
        actionReminderService.syncRemindersForAction(savedAction);
        pendingActions.stream()
                .skip(1)
                .forEach(duplicate -> futureActionCancellationService.cancelPendingAction(
                        duplicate,
                        "A newer recommendation replaced this pending action."
                ));

        return savedAction;
    }
}

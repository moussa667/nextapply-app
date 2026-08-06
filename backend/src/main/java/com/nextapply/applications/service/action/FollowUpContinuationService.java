package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.recommendation.ActionRecommendationCandidate;
import com.nextapply.applications.service.recommendation.FollowUpPolicyService;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowUpContinuationService {

    private final ApplicationActionRepository actionRepository;
    private final FollowUpPolicyService followUpPolicyService;
    private final FutureActionCancellationService futureActionCancellationService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public Optional<ApplicationAction> ensureFollowUp2(Application application) {
        if (followUpPolicyService.findBlockingReason(application).isPresent()) {
            return Optional.empty();
        }

        Optional<ActionRecommendationCandidate> candidate = followUpPolicyService.findNextFormalFollowUp(application)
                .filter(action -> action.actionType() == ApplicationActionType.FOLLOW_UP_2);
        if (candidate.isEmpty()) {
            return Optional.empty();
        }

        List<ApplicationAction> pendingActions = actionRepository
                .findAllByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionType.FOLLOW_UP_2,
                        ApplicationActionStatus.PENDING
                );

        ApplicationAction action = pendingActions.isEmpty() ? new ApplicationAction() : pendingActions.getFirst();
        action.setApplication(application);
        action.setActionType(ApplicationActionType.FOLLOW_UP_2);
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(candidate.get().recommendedFor());
        action.setChannel(candidate.get().channel());
        action.setTargetContact(candidate.get().targetContact());
        action.setReasoningSummary(candidate.get().reasoningSummary());
        action.setCompletedAt(null);
        action.setSkippedAt(null);
        action.setCanceledAt(null);
        action.setCanceledByRule(false);

        ApplicationAction savedAction = actionRepository.saveAndFlush(action);
        actionReminderService.syncRemindersForAction(savedAction);
        pendingActions.stream()
                .skip(1)
                .forEach(duplicate -> futureActionCancellationService.cancelPendingAction(
                        duplicate,
                        "A newer FOLLOW_UP_2 recommendation replaced this pending action."
                ));

        return Optional.of(savedAction);
    }
}

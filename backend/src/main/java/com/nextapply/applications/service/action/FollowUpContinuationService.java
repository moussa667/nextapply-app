package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FollowUpContinuationService {

    private final ApplicationActionRepository actionRepository;
    private final ApplicationActionPlanningService planningService;
    private final FutureActionCancellationService futureActionCancellationService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public Optional<ApplicationAction> ensureFollowUp2(Application application) {
        planningService.reconcile(application);

        List<ApplicationAction> pendingActions = actionRepository
                .findAllByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionType.FOLLOW_UP_2,
                        ApplicationActionStatus.PENDING
                );

        if (pendingActions.isEmpty()) {
            return Optional.empty();
        }

        ApplicationAction action = pendingActions.getFirst();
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

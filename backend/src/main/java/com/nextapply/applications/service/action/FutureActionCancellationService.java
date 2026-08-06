package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FutureActionCancellationService {

    private final ApplicationActionRepository actionRepository;
    private final ActionReminderService actionReminderService;

    public void cancelPendingActions(Application application, String reason) {
        actionRepository.findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionStatus.PENDING
                )
                .forEach(action -> cancelPendingAction(action, reason));
    }

    public void cancelPendingActionsByType(
            Application application,
            ApplicationActionType actionType,
            String reason
    ) {
        List<ApplicationAction> actions = actionRepository.findAllByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                application,
                actionType,
                ApplicationActionStatus.PENDING
        );
        actions.forEach(action -> cancelPendingAction(action, reason));
    }

    public void cancelPendingAction(ApplicationAction action, String reason) {
        if (action.getStatus() != ApplicationActionStatus.PENDING) {
            return;
        }

        action.setStatus(ApplicationActionStatus.CANCELED);
        action.setCompletedAt(null);
        action.setSkippedAt(null);
        action.setCanceledAt(Instant.now());
        action.setCanceledByRule(true);
        action.setReasoningSummary(appendNote(
                action.getReasoningSummary(),
                "Canceled because action is no longer valid: " + reason
        ));
        actionReminderService.cancelActiveReminders(action, reason);
    }

    private String appendNote(String existingSummary, String note) {
        if (existingSummary == null || existingSummary.isBlank()) {
            return note;
        }

        return existingSummary + "\n\n" + note;
    }
}

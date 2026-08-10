package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NudgeRecommendationService {

    private final ApplicationActionRepository actionRepository;
    private final ApplicationActionPlanningService planningService;

    public Optional<ActionRecommendationCandidate> recommendNudge(
            Application application,
            java.time.LocalDate formalFollowUpDate
    ) {
        planningService.reconcile(application);
        List<ApplicationAction> actions = actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application);
        return actions.stream()
                .filter(action -> action.getStatus() == ApplicationActionStatus.PENDING)
                .filter(action -> action.getActionType() == ApplicationActionType.SEND_NUDGE
                        || action.getActionType() == ApplicationActionType.NUDGE)
                .findFirst()
                .map(action -> new ActionRecommendationCandidate(
                        action.getActionType(),
                        action.getRecommendedFor(),
                        action.getChannel(),
                        action.getTargetContact(),
                        action.getReasoningSummary() == null
                                ? "Adaptive planning scheduled this nudge."
                                : action.getReasoningSummary()
                ));
    }
}

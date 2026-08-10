package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FollowUpPolicyService {

    private final ApplicationActionRepository actionRepository;
    private final ApplicationActionPlanningService planningService;

    public Optional<String> findBlockingReason(Application application) {
        return planningService.findBlockingReasonKey(application);
    }

    public Optional<ActionRecommendationCandidate> findNextFormalFollowUp(Application application) {
        planningService.reconcile(application);
        return actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application)
                .stream()
                .filter(action -> action.getStatus() == ApplicationActionStatus.PENDING)
                .filter(action -> action.getActionType() == ApplicationActionType.FOLLOW_UP_1
                        || action.getActionType() == ApplicationActionType.FOLLOW_UP_2)
                .findFirst()
                .map(this::toCandidate);
    }

    private ActionRecommendationCandidate toCandidate(ApplicationAction action) {
        return new ActionRecommendationCandidate(
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getTargetContact(),
                action.getReasoningSummary() == null ? "Adaptive planning scheduled this follow-up." : action.getReasoningSummary()
        );
    }

}

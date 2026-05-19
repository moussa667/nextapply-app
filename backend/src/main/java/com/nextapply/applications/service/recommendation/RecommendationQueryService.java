package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class RecommendationQueryService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final FollowUpPolicyService followUpPolicyService;
    private final ActionSyncService actionSyncService;

    @Transactional
    public ApplicationRecommendationResponse getCurrentRecommendation(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        Optional<String> blockingReason = followUpPolicyService.findBlockingReason(application);
        actionSyncService.syncApplication(application);

        if (blockingReason.isPresent()) {
            return ApplicationRecommendationResponse.blocked(blockingReason.get());
        }

        List<ApplicationAction> pendingActions = actionRepository.findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionStatus.PENDING
                )
                .stream()
                .filter(action -> action.getRecommendedFor() != null)
                .sorted(Comparator
                        .comparing(ApplicationAction::getRecommendedFor)
                        .thenComparing(action -> priority(action.getActionType()))
                        .thenComparing(ApplicationAction::getCreatedAt))
                .toList();

        if (pendingActions.isEmpty()) {
            return ApplicationRecommendationResponse.none("No follow-up or nudge is currently recommended.");
        }

        return toResponse(pickRecommendation(pendingActions, LocalDate.now()));
    }

    private ApplicationRecommendationResponse toResponse(ApplicationAction action) {
        return new ApplicationRecommendationResponse(
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getReasoningSummary(),
                false,
                null
        );
    }

    private ApplicationAction pickRecommendation(List<ApplicationAction> pendingActions, LocalDate today) {
        return pendingActions.stream()
                .filter(action -> !action.getRecommendedFor().isAfter(today))
                .findFirst()
                .orElseGet(() -> pendingActions.getFirst());
    }

    private int priority(ApplicationActionType actionType) {
        return switch (actionType) {
            case FOLLOW_UP_1 -> 0;
            case FOLLOW_UP_2 -> 1;
            case NUDGE -> 2;
            case NOTE -> 3;
        };
    }
}

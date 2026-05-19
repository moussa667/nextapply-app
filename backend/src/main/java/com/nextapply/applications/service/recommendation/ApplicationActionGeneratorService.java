package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApplicationActionGeneratorService {

    private final ApplicationActionRepository actionRepository;
    private final FollowUpPolicyService followUpPolicyService;
    private final NudgeRecommendationService nudgeRecommendationService;

    @Transactional
    public RecommendationGenerationResult generateCurrentRecommendation(Application application) {
        Optional<String> blockingReason = followUpPolicyService.findBlockingReason(application);
        if (blockingReason.isPresent()) {
            cancelPendingActions(application, blockingReason.get());
            return RecommendationGenerationResult.blocked(blockingReason.get());
        }

        Optional<ActionRecommendationCandidate> formalFollowUp = followUpPolicyService.findNextFormalFollowUp(
                application
        );
        LocalDate today = LocalDate.now();

        if (formalFollowUp.isPresent() && !formalFollowUp.get().recommendedFor().isAfter(today)) {
            return RecommendationGenerationResult.action(upsertPendingAction(application, formalFollowUp.get()));
        }

        Optional<ActionRecommendationCandidate> nudge = nudgeRecommendationService.recommendNudge(
                application,
                formalFollowUp.map(ActionRecommendationCandidate::recommendedFor).orElse(null)
        );
        if (nudge.isPresent()) {
            return RecommendationGenerationResult.action(upsertPendingAction(application, nudge.get()));
        }

        if (formalFollowUp.isPresent()) {
            return RecommendationGenerationResult.action(upsertPendingAction(application, formalFollowUp.get()));
        }

        return RecommendationGenerationResult.none("No follow-up or nudge is currently recommended.");
    }

    private ApplicationAction upsertPendingAction(
            Application application,
            ActionRecommendationCandidate candidate
    ) {
        ApplicationAction action = actionRepository
                .findFirstByApplicationAndActionTypeAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        candidate.actionType(),
                        ApplicationActionStatus.PENDING
                )
                .orElseGet(ApplicationAction::new);

        action.setApplication(application);
        action.setActionType(candidate.actionType());
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setRecommendedFor(candidate.recommendedFor());
        action.setChannel(candidate.channel());
        action.setTargetContact(candidate.targetContact());
        action.setReasoningSummary(candidate.reasoningSummary());

        return actionRepository.saveAndFlush(action);
    }

    private void cancelPendingActions(Application application, String blockingReason) {
        Instant now = Instant.now();
        actionRepository.findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionStatus.PENDING
                )
                .forEach(action -> {
                    action.setStatus(ApplicationActionStatus.CANCELED);
                    action.setCanceledAt(now);
                    action.setCanceledByRule(true);
                    action.setReasoningSummary("Canceled because recommendation is blocked: " + blockingReason);
                });
    }
}

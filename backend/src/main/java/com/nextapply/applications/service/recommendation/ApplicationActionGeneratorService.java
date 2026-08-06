package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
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
    private final ApplicationRepository applicationRepository;
    private final FollowUpPolicyService followUpPolicyService;
    private final NudgeRecommendationService nudgeRecommendationService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public RecommendationGenerationResult generateCurrentRecommendation(Application application) {
        if (application == null || application.getId() == null) {
            return RecommendationGenerationResult.none("Application context is missing.");
        }

        Application lockedApplication = applicationRepository.findByIdForUpdate(application.getId())
                .orElse(application);

        Optional<String> blockingReason = followUpPolicyService.findBlockingReason(lockedApplication);
        if (blockingReason.isPresent()) {
            cancelPendingActions(lockedApplication, blockingReason.get());
            return RecommendationGenerationResult.blocked(blockingReason.get());
        }

        Optional<ActionRecommendationCandidate> formalFollowUp = followUpPolicyService.findNextFormalFollowUp(
                lockedApplication
        );
        LocalDate today = LocalDate.now();

        if (formalFollowUp.isPresent() && !formalFollowUp.get().recommendedFor().isAfter(today)) {
            return RecommendationGenerationResult.action(upsertPendingAction(lockedApplication, formalFollowUp.get()));
        }

        Optional<ActionRecommendationCandidate> nudge = nudgeRecommendationService.recommendNudge(
                lockedApplication,
                formalFollowUp.map(ActionRecommendationCandidate::recommendedFor).orElse(null)
        );
        if (nudge.isPresent()) {
            return RecommendationGenerationResult.action(upsertPendingAction(lockedApplication, nudge.get()));
        }

        if (formalFollowUp.isPresent()) {
            return RecommendationGenerationResult.action(upsertPendingAction(lockedApplication, formalFollowUp.get()));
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
        action.setUsedMessageTemplateId(null);
        action.setMessageSubjectSnapshot(null);
        action.setMessageBodySnapshot(null);

        ApplicationAction savedAction = actionRepository.saveAndFlush(action);
        actionReminderService.syncRemindersForAction(savedAction);
        return savedAction;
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
                    actionReminderService.cancelActiveReminders(action, blockingReason);
                });
    }
}

package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NudgeRecommendationService {

    private final ApplicationActionRepository actionRepository;
    private final WorkingDayService workingDayService;
    private final FollowUpFeasibilityService followUpFeasibilityService;

    public Optional<ActionRecommendationCandidate> recommendNudge(
            Application application,
            LocalDate formalFollowUpDate
    ) {
        LocalDate nudgeDate = workingDayService.nextWorkingDayOnOrAfter(LocalDate.now());
        if (formalFollowUpDate != null && formalFollowUpDate.equals(nudgeDate)) {
            return Optional.empty();
        }

        FollowUpFeasibilityContext followUpContext = followUpFeasibilityService.resolve(application);
        Optional<ApplicationContact> targetContact = Optional.ofNullable(followUpContext.nudgeContact());
        if (targetContact.isEmpty()) {
            return Optional.empty();
        }

        Optional<ApplicationActionChannel> channel = inferChannel(targetContact.get());
        if (channel.isEmpty()) {
            return Optional.empty();
        }

        List<ApplicationAction> actions = actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application);

        Optional<ApplicationAction> pendingNudge = actions.stream()
                .filter(action -> action.getActionType() == ApplicationActionType.NUDGE)
                .filter(action -> action.getStatus() == ApplicationActionStatus.PENDING)
                .findFirst();
        if (pendingNudge.isPresent()) {
            return Optional.of(new ActionRecommendationCandidate(
                    ApplicationActionType.NUDGE,
                    pendingNudge.get().getRecommendedFor() == null ? nudgeDate : pendingNudge.get().getRecommendedFor(),
                    pendingNudge.get().getChannel() == ApplicationActionChannel.EMAIL
                            || pendingNudge.get().getChannel() == ApplicationActionChannel.LINKEDIN
                            ? pendingNudge.get().getChannel()
                            : channel.get(),
                    targetContact.get(),
                    pendingNudge.get().getReasoningSummary() == null
                            ? "Un contact manuel est disponible et aucune relance formelle n'est prévue le même jour."
                            : pendingNudge.get().getReasoningSummary()
            ));
        }

        boolean nudgeAlreadyUsed = actions.stream()
                .filter(action -> action.getActionType() == ApplicationActionType.NUDGE)
                .anyMatch(this::countsAsUsedAction);
        if (nudgeAlreadyUsed) {
            return Optional.empty();
        }

        return Optional.of(new ActionRecommendationCandidate(
                ApplicationActionType.NUDGE,
                nudgeDate,
                channel.get(),
                targetContact.get(),
                "Un contact manuel est disponible et aucune relance formelle n'est prévue le même jour."
        ));
    }

    private Optional<ApplicationActionChannel> inferChannel(ApplicationContact contact) {
        if (contact.getLinkedinUrl() != null && !contact.getLinkedinUrl().isBlank()) {
            return Optional.of(ApplicationActionChannel.LINKEDIN);
        }

        if (contact.getEmail() != null && !contact.getEmail().isBlank()) {
            return Optional.of(ApplicationActionChannel.EMAIL);
        }

        return Optional.empty();
    }

    private boolean countsAsUsedAction(ApplicationAction action) {
        return switch (action.getStatus()) {
            case PENDING, DONE, SKIPPED -> true;
            case CANCELED -> !action.isCanceledByRule();
        };
    }
}

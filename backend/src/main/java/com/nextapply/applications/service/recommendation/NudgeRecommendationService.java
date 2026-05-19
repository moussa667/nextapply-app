package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationContactRepository;
import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NudgeRecommendationService {

    private final ApplicationActionRepository actionRepository;
    private final ApplicationContactRepository contactRepository;
    private final WorkingDayService workingDayService;

    public Optional<ActionRecommendationCandidate> recommendNudge(
            Application application,
            LocalDate formalFollowUpDate
    ) {
        LocalDate nudgeDate = workingDayService.nextWorkingDayOnOrAfter(LocalDate.now());
        if (formalFollowUpDate != null && formalFollowUpDate.equals(nudgeDate)) {
            return Optional.empty();
        }

        boolean nudgeAlreadyUsed = actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application)
                .stream()
                .filter(action -> action.getActionType() == ApplicationActionType.NUDGE)
                .anyMatch(this::countsAsUsedAction);
        if (nudgeAlreadyUsed) {
            return Optional.empty();
        }

        return findTargetContact(application)
                .map(contact -> new ActionRecommendationCandidate(
                        ApplicationActionType.NUDGE,
                        nudgeDate,
                        inferChannel(contact),
                        contact,
                        "A contact is available and no formal follow-up is scheduled for the same day."
                ));
    }

    private Optional<ApplicationContact> findTargetContact(Application application) {
        return contactRepository.findFirstByApplicationAndPrimaryContactTrueOrderByCreatedAtAsc(application)
                .or(() -> contactRepository.findAllByApplicationOrderByPrimaryContactDescCreatedAtDesc(application)
                        .stream()
                        .findFirst());
    }

    private ApplicationActionChannel inferChannel(ApplicationContact contact) {
        if (contact.getEmail() != null && !contact.getEmail().isBlank()) {
            return ApplicationActionChannel.EMAIL;
        }

        if (contact.getLinkedinUrl() != null && !contact.getLinkedinUrl().isBlank()) {
            return ApplicationActionChannel.LINKEDIN;
        }

        return ApplicationActionChannel.OTHER;
    }

    private boolean countsAsUsedAction(ApplicationAction action) {
        return switch (action.getStatus()) {
            case PENDING, DONE, SKIPPED -> true;
            case CANCELED -> !action.isCanceledByRule();
        };
    }
}

package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FollowUpPolicyService {

    private static final Set<ApplicationStatus> BLOCKING_STATUSES = EnumSet.of(
            ApplicationStatus.REJECTED,
            ApplicationStatus.HIRED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.TECHNICAL_TEST
    );
    private static final Set<ApplicationActionStatus> USED_ACTION_STATUSES = EnumSet.of(
            ApplicationActionStatus.PENDING,
            ApplicationActionStatus.DONE,
            ApplicationActionStatus.SKIPPED
    );

    private final ApplicationActionRepository actionRepository;
    private final WorkingDayService workingDayService;

    public Optional<String> findBlockingReason(Application application) {
        if (application.isArchived()) {
            return Optional.of("Application is archived");
        }

        if (application.isDoNotFollowUp()) {
            return Optional.of("Application is marked do not follow up");
        }

        if (BLOCKING_STATUSES.contains(application.getCurrentStatus())) {
            return Optional.of("Status is " + application.getCurrentStatus());
        }

        return Optional.empty();
    }

    public Optional<ActionRecommendationCandidate> findNextFormalFollowUp(Application application) {
        if (findBlockingReason(application).isPresent()) {
            return Optional.empty();
        }

        List<ApplicationAction> actions = actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(
                application
        );

        Optional<ApplicationAction> pendingFollowUp1 = findUsedAction(
                actions,
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionStatus.PENDING
        );
        if (pendingFollowUp1.isPresent()) {
            return Optional.of(toCandidate(
                    pendingFollowUp1.get(),
                    "Follow-up 1 is already planned."
            ));
        }

        Optional<ApplicationAction> pendingFollowUp2 = findUsedAction(
                actions,
                ApplicationActionType.FOLLOW_UP_2,
                ApplicationActionStatus.PENDING
        );
        if (pendingFollowUp2.isPresent()) {
            return Optional.of(toCandidate(
                    pendingFollowUp2.get(),
                    "Follow-up 2 is already planned."
            ));
        }

        boolean followUp1Used = hasUsedAction(actions, ApplicationActionType.FOLLOW_UP_1);
        if (!followUp1Used) {
            int delay = followUp1DelayInWorkingDays(application);
            LocalDate recommendedFor = workingDayService.addWorkingDays(
                    application.getEffectiveApplicationDate(),
                    delay
            );
            return Optional.of(new ActionRecommendationCandidate(
                    ApplicationActionType.FOLLOW_UP_1,
                    recommendedFor,
                    ApplicationActionChannel.EMAIL,
                    null,
                    followUp1Reasoning(application, delay)
            ));
        }

        Optional<ApplicationAction> completedFollowUp1 = findUsedAction(
                actions,
                ApplicationActionType.FOLLOW_UP_1,
                ApplicationActionStatus.DONE
        );
        boolean followUp2Used = hasUsedAction(actions, ApplicationActionType.FOLLOW_UP_2);
        if (completedFollowUp1.isPresent() && !followUp2Used) {
            LocalDate baseDate = completedFollowUp1.get().getCompletedAt() == null
                    ? completedFollowUp1.get().getRecommendedFor()
                    : completedFollowUp1.get().getCompletedAt().atZone(ZoneOffset.UTC).toLocalDate();
            LocalDate recommendedFor = workingDayService.addWorkingDays(baseDate, 5);
            return Optional.of(new ActionRecommendationCandidate(
                    ApplicationActionType.FOLLOW_UP_2,
                    recommendedFor,
                    ApplicationActionChannel.EMAIL,
                    null,
                    "Follow-up 2 is possible because follow-up 1 is completed; maximum two formal follow-ups."
            ));
        }

        return Optional.empty();
    }

    private int followUp1DelayInWorkingDays(Application application) {
        CompanyType companyType = CompanyType.from(application.getCompanyType());
        return switch (companyType) {
            case STARTUP, PME -> 4;
            case ESN, BANK, LARGE_COMPANY, OTHER -> 5;
        };
    }

    private String followUp1Reasoning(Application application, int delay) {
        CompanyType companyType = CompanyType.from(application.getCompanyType());
        return companyType.label()
                + " + application sent "
                + delay
                + " working days ago or more from the effective application date.";
    }

    private Optional<ApplicationAction> findUsedAction(
            List<ApplicationAction> actions,
            ApplicationActionType actionType,
            ApplicationActionStatus status
    ) {
        return actions.stream()
                .filter(action -> action.getActionType() == actionType)
                .filter(action -> action.getStatus() == status)
                .findFirst();
    }

    private boolean hasUsedAction(List<ApplicationAction> actions, ApplicationActionType actionType) {
        return actions.stream()
                .filter(action -> action.getActionType() == actionType)
                .anyMatch(action -> USED_ACTION_STATUSES.contains(action.getStatus()));
    }

    private ActionRecommendationCandidate toCandidate(ApplicationAction action, String fallbackReasoning) {
        String reasoning = action.getReasoningSummary() == null ? fallbackReasoning : action.getReasoningSummary();
        return new ActionRecommendationCandidate(
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getTargetContact(),
                reasoning
        );
    }

    private enum CompanyType {
        STARTUP("Startup"),
        PME("PME"),
        ESN("ESN"),
        BANK("Bank"),
        LARGE_COMPANY("Large company"),
        OTHER("Company type OTHER");

        private final String label;

        CompanyType(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }

        static CompanyType from(String rawValue) {
            if (rawValue == null || rawValue.isBlank()) {
                return OTHER;
            }

            String normalized = rawValue.trim()
                    .toUpperCase(Locale.ROOT)
                    .replace('-', '_')
                    .replace(' ', '_');
            try {
                return CompanyType.valueOf(normalized);
            } catch (IllegalArgumentException exception) {
                return OTHER;
            }
        }
    }
}

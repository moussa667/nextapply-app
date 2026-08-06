package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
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
    private final ApplicationActionRepository actionRepository;
    private final WorkingDayService workingDayService;
    private final FollowUpFeasibilityService followUpFeasibilityService;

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

        FollowUpFeasibilityContext followUpContext = followUpFeasibilityService.resolve(application);
        if (!followUpContext.directFormalFollowUpPossible()) {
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
                    "La relance formelle 1 est déjà planifiée.",
                    followUpContext.formalFollowUpContact()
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
                    "La relance formelle 2 est déjà planifiée.",
                    followUpContext.formalFollowUpContact()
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
                    followUpContext.formalFollowUpContact(),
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
                    followUpContext.formalFollowUpContact(),
                    "La relance formelle 2 est possible car la relance 1 a déjà été faite. Maximum: deux relances formelles."
            ));
        }

        return Optional.empty();
    }

    private int followUp1DelayInWorkingDays(Application application) {
        ApplicationCompanyType companyType = resolveCompanyType(application);
        return switch (companyType) {
            case STARTUP, PME -> 4;
            case ESN, BANK, LARGE_COMPANY, OTHER -> 5;
        };
    }

    private String followUp1Reasoning(Application application, int delay) {
        ApplicationCompanyType companyType = resolveCompanyType(application);
        return companyType.label()
                + " : relance formelle réaliste après "
                + delay
                + " jours ouvrables à partir de la date effective.";
    }

    private ApplicationCompanyType resolveCompanyType(Application application) {
        ApplicationCompanyType companyType = ApplicationCompanyType.fromStoredValue(application.getCompanyType());
        return companyType == null ? ApplicationCompanyType.OTHER : companyType;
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
                .anyMatch(this::countsAsUsedAction);
    }

    private boolean countsAsUsedAction(ApplicationAction action) {
        return switch (action.getStatus()) {
            case PENDING, DONE, SKIPPED -> true;
            case CANCELED -> !action.isCanceledByRule();
        };
    }

    private ActionRecommendationCandidate toCandidate(
            ApplicationAction action,
            String fallbackReasoning,
            com.nextapply.applications.entity.ApplicationContact fallbackTargetContact
    ) {
        String reasoning = action.getReasoningSummary() == null ? fallbackReasoning : action.getReasoningSummary();
        return new ActionRecommendationCandidate(
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                action.getTargetContact() == null ? fallbackTargetContact : action.getTargetContact(),
                reasoning
        );
    }

}

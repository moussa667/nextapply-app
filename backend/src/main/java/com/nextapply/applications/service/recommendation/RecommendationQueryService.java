package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.enums.RecommendationTargetType;
import com.nextapply.applications.enums.SuggestedMessageApproach;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.ArrayList;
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
    private final FollowUpPolicyService followUpPolicyService;
    private final ActionSyncService actionSyncService;
    private final FollowUpFeasibilityService followUpFeasibilityService;
    private final ActionQueryService actionQueryService;

    @Transactional
    public ApplicationRecommendationResponse getCurrentRecommendation(User currentUser, UUID applicationId) {
        Application application = applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));

        actionSyncService.syncApplication(application);
        List<ApplicationAction> actions = actionQueryService.loadSortedActions(application);
        return buildCurrentRecommendation(application, actions, LocalDate.now());
    }

    public ApplicationRecommendationResponse buildCurrentRecommendation(
            Application application,
            List<ApplicationAction> actionTimeline,
            LocalDate today
    ) {
        FollowUpFeasibilityContext followUpContext = followUpFeasibilityService.resolve(application);

        if (followUpPolicyService.findBlockingReason(application).isPresent()) {
            return ApplicationRecommendationResponse.blocked(
                    blockingReasonKey(application),
                    followUpContext.followUpFeasibility(),
                    "appDetail.recommendation.title.blocked",
                    buildBlockedGuidanceKeys()
            );
        }

        List<ApplicationAction> pendingActions = actionTimeline.stream()
                .filter(action -> action.getStatus() == ApplicationActionStatus.PENDING)
                .filter(action -> action.getRecommendedFor() != null)
                .toList();

        if (pendingActions.isEmpty()) {
            if (followUpContext.shouldFindContactFirst()) {
                return findContactFirstResponse(followUpContext);
            }

            return ApplicationRecommendationResponse.none(
                    "appDetail.recommendation.reason.none",
                    followUpContext.followUpFeasibility(),
                    "appDetail.recommendation.title.none",
                    List.of(
                            "appDetail.recommendation.steps.none.noUrgency",
                            "appDetail.recommendation.steps.none.returnIfContextChanges"
                    )
            );
        }

        ApplicationAction recommendation = pickRecommendation(pendingActions, today);
        if (recommendation.getRecommendedFor() != null && recommendation.getRecommendedFor().isAfter(today)) {
            return waitResponse(recommendation, followUpContext);
        }

        return actionableResponse(recommendation, followUpContext);
    }

    private ApplicationRecommendationResponse actionableResponse(
            ApplicationAction action,
            FollowUpFeasibilityContext followUpContext
    ) {
        RecommendationKind recommendationKind = action.getActionType() == ApplicationActionType.NUDGE
                ? RecommendationKind.NUDGE
                : RecommendationKind.FORMAL_FOLLOW_UP;
        return new ApplicationRecommendationResponse(
                recommendationKind,
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                followUpContext.followUpFeasibility(),
                defaultReasoningKey(action, recommendationKind),
                false,
                null,
                recommendationKind == RecommendationKind.NUDGE
                        ? "appDetail.recommendation.title.nudge"
                        : "appDetail.recommendation.title.formalFollowUp",
                buildActionGuidanceKeys(action, recommendationKind, followUpContext),
                resolveTargetType(action.getTargetContact(), recommendationKind),
                resolveMessageApproach(action, recommendationKind)
        );
    }

    private ApplicationRecommendationResponse waitResponse(
            ApplicationAction action,
            FollowUpFeasibilityContext followUpContext
    ) {
        return new ApplicationRecommendationResponse(
                RecommendationKind.WAIT,
                action.getActionType(),
                action.getRecommendedFor(),
                action.getChannel(),
                followUpContext.followUpFeasibility(),
                defaultReasoningKey(action, RecommendationKind.WAIT),
                false,
                null,
                "appDetail.recommendation.title.wait",
                buildWaitGuidanceKeys(action),
                resolveTargetType(action.getTargetContact(), RecommendationKind.WAIT),
                SuggestedMessageApproach.WAIT_AND_MONITOR
        );
    }

    private ApplicationRecommendationResponse findContactFirstResponse(FollowUpFeasibilityContext followUpContext) {
        return new ApplicationRecommendationResponse(
                RecommendationKind.FIND_CONTACT_FIRST,
                null,
                null,
                null,
                followUpContext.followUpFeasibility(),
                "appDetail.recommendation.reason.findContactFirst",
                false,
                null,
                "appDetail.recommendation.title.findContactFirst",
                buildFindContactGuidanceKeys(followUpContext),
                RecommendationTargetType.RECRUITER,
                SuggestedMessageApproach.FIRST_CONTACT_MESSAGE
        );
    }

    private ApplicationAction pickRecommendation(List<ApplicationAction> pendingActions, LocalDate today) {
        return pendingActions.stream()
                .filter(action -> !action.getRecommendedFor().isAfter(today))
                .findFirst()
                .orElseGet(() -> pendingActions.getFirst());
    }

    private String defaultReasoningKey(ApplicationAction action, RecommendationKind recommendationKind) {
        return switch (recommendationKind) {
            case FORMAL_FOLLOW_UP -> "appDetail.recommendation.reason.formalFollowUp";
            case NUDGE -> "appDetail.recommendation.reason.nudge";
            case WAIT -> "appDetail.recommendation.reason.wait";
            case FIND_CONTACT_FIRST -> "appDetail.recommendation.reason.findContactFirst";
            case NO_ACTION -> "appDetail.recommendation.reason.none";
        };
    }

    private List<String> buildBlockedGuidanceKeys() {
        return List.of(
                "appDetail.recommendation.steps.blocked.trackingPaused",
                "appDetail.recommendation.steps.blocked.reviewCurrentState",
                "appDetail.recommendation.steps.blocked.updateIfContextChanges"
        );
    }

    private List<String> buildActionGuidanceKeys(
            ApplicationAction action,
            RecommendationKind recommendationKind,
            FollowUpFeasibilityContext followUpContext
    ) {
        if (recommendationKind == RecommendationKind.FORMAL_FOLLOW_UP) {
            List<String> steps = new ArrayList<>();
            steps.add("appDetail.recommendation.steps.formal.channelCredible");
            steps.add("appDetail.recommendation.steps.formal.remindValue");
            steps.add(action.getTargetContact() != null || followUpContext.hasKnownRecruiterEmail()
                    ? "appDetail.recommendation.steps.formal.useSpecificContact"
                    : "appDetail.recommendation.steps.formal.keepMessagePrecise");
            return steps;
        }

        List<String> steps = new ArrayList<>();
        steps.add("appDetail.recommendation.steps.nudge.directFollowUpNotBest");
        steps.add("appDetail.recommendation.steps.nudge.useStoredManualContact");
        steps.add(action.getChannel() == ApplicationActionChannel.LINKEDIN
                ? "appDetail.recommendation.steps.nudge.linkedin"
                : "appDetail.recommendation.steps.nudge.email");
        return steps;
    }

    private List<String> buildWaitGuidanceKeys(ApplicationAction action) {
        List<String> steps = new ArrayList<>();
        steps.add("appDetail.recommendation.steps.wait.actionAlreadyPlanned");
        steps.add("appDetail.recommendation.steps.wait.keepRhythm");
        if (action.getActionType() == ApplicationActionType.NUDGE) {
            steps.add("appDetail.recommendation.steps.wait.prepareNudge");
        } else {
            steps.add("appDetail.recommendation.steps.wait.prepareFormalFollowUp");
        }
        return steps;
    }

    private List<String> buildFindContactGuidanceKeys(FollowUpFeasibilityContext followUpContext) {
        List<String> steps = new ArrayList<>();
        steps.add(channelSpecificGuidanceKey(followUpContext));
        if (followUpContext.hasKnownRecruiterEmail() || followUpContext.hasKnownRecruiterLinkedin()) {
            steps.add("appDetail.recommendation.steps.findContact.addKnownSignal");
        } else {
            steps.add("appDetail.recommendation.steps.findContact.searchManually");
        }
        steps.add("appDetail.recommendation.steps.findContact.addThenNudge");
        return steps;
    }

    private String channelSpecificGuidanceKey(FollowUpFeasibilityContext followUpContext) {
        return switch (followUpContext.applicationChannel()) {
            case COMPANY_WEBSITE, WELCOME_TO_THE_JUNGLE, JOB_BOARD ->
                    "appDetail.recommendation.steps.findContact.portal";
            case LINKEDIN_EASY_APPLY ->
                    "appDetail.recommendation.steps.findContact.linkedinEasyApply";
            case OTHER, UNKNOWN ->
                    "appDetail.recommendation.steps.findContact.unknownChannel";
            case REFERRAL, RECRUITER_OUTREACH ->
                    "appDetail.recommendation.steps.findContact.referralOrOutreach";
            case DIRECT_EMAIL ->
                    "appDetail.recommendation.steps.findContact.directEmailWithoutContact";
        };
    }

    private String blockingReasonKey(Application application) {
        if (application.isArchived()) {
            return "appDetail.recommendation.blocking.archived";
        }

        if (application.isDoNotFollowUp()) {
            return "appDetail.recommendation.blocking.doNotFollowUp";
        }

        ApplicationStatus status = application.getCurrentStatus();
        if (status == null) {
            return "appDetail.recommendation.blocking.generic";
        }

        return switch (status) {
            case REJECTED -> "appDetail.recommendation.blocking.statusRejected";
            case HIRED -> "appDetail.recommendation.blocking.statusHired";
            case INTERVIEW -> "appDetail.recommendation.blocking.statusInterview";
            case TECHNICAL_TEST -> "appDetail.recommendation.blocking.statusTechnicalTest";
            default -> "appDetail.recommendation.blocking.generic";
        };
    }

    private RecommendationTargetType resolveTargetType(
            ApplicationContact targetContact,
            RecommendationKind recommendationKind
    ) {
        if (targetContact != null && targetContact.getContactType() != null) {
            return mapTargetType(targetContact.getContactType());
        }

        return switch (recommendationKind) {
            case FORMAL_FOLLOW_UP, NUDGE, FIND_CONTACT_FIRST -> RecommendationTargetType.RECRUITER;
            case WAIT, NO_ACTION -> null;
        };
    }

    private RecommendationTargetType mapTargetType(ApplicationContactType contactType) {
        return switch (contactType) {
            case RECRUITER -> RecommendationTargetType.RECRUITER;
            case HR -> RecommendationTargetType.HR;
            case HIRING_MANAGER -> RecommendationTargetType.HIRING_MANAGER;
            case REFERRER, OTHER -> RecommendationTargetType.TEAM_MEMBER;
        };
    }

    private SuggestedMessageApproach resolveMessageApproach(
            ApplicationAction action,
            RecommendationKind recommendationKind
    ) {
        if (recommendationKind == RecommendationKind.FORMAL_FOLLOW_UP) {
            return SuggestedMessageApproach.FOLLOW_UP_EMAIL;
        }

        if (recommendationKind == RecommendationKind.NUDGE) {
            return action.getChannel() == ApplicationActionChannel.LINKEDIN
                    ? SuggestedMessageApproach.LINKEDIN_NUDGE
                    : SuggestedMessageApproach.EMAIL_NUDGE;
        }

        return SuggestedMessageApproach.WAIT_AND_MONITOR;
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

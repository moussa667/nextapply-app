package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.dto.ApplicationRecommendationResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.enums.RecommendationTargetType;
import com.nextapply.applications.enums.SuggestedMessageApproach;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.action.ActionTimingStatusResolver;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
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
    private final ActionSyncService actionSyncService;
    private final FollowUpFeasibilityService followUpFeasibilityService;
    private final ActionQueryService actionQueryService;
    private final ApplicationActionPlanningService planningService;
    private final ActionTimingStatusResolver timingStatusResolver;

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

        var blockingReason = planningService.findBlockingReasonKey(application);
        if (blockingReason.isPresent()) {
            return ApplicationRecommendationResponse.blocked(
                    blockingReason.get(),
                    followUpContext.followUpFeasibility(),
                    "appDetail.recommendation.title.blocked",
                    List.of(
                            "appDetail.recommendation.steps.blocked.trackingPaused",
                            "appDetail.recommendation.steps.blocked.reviewCurrentState",
                            "appDetail.recommendation.steps.blocked.updateIfContextChanges"
                    )
            );
        }

        List<ApplicationAction> pendingActions = actionTimeline.stream()
                .filter(action -> action.getStatus() == com.nextapply.applications.enums.ApplicationActionStatus.PENDING)
                .filter(action -> action.getActionType() != ApplicationActionType.NOTE)
                .toList();

        if (pendingActions.isEmpty()) {
            if (followUpContext.shouldFindContactFirst()) {
                boolean contactIdentifiedButChannelUnknown = followUpContext.hasStoredContacts();
                ApplicationContact identifiedContact = contactIdentifiedButChannelUnknown
                        ? followUpContext.contacts().stream().findFirst().orElse(null)
                        : null;

                return new ApplicationRecommendationResponse(
                        RecommendationKind.CONTACT_PREP,
                        ApplicationActionType.FIND_CONTACT,
                        null,
                        null,
                        null,
                        null,
                        null,
                        followUpContext.followUpFeasibility(),
                        contactIdentifiedButChannelUnknown
                                ? "appDetail.recommendation.reason.contactChannelUnknown"
                                : "appDetail.recommendation.reason.findContactFirst",
                        contactIdentifiedButChannelUnknown
                                ? "Un contact est deja enregistre pour cette candidature, mais aucun canal de relance (LinkedIn ou email) n'est encore renseigne. Complete son canal de contact pour debloquer la suite."
                                : "Aucun canal humain fiable n'est encore disponible. Le meilleur prochain geste est de trouver un contact avant d'envoyer un message.",
                        false,
                        null,
                        contactIdentifiedButChannelUnknown
                                ? "appDetail.recommendation.title.contactChannelUnknown"
                                : "appDetail.recommendation.title.findContactFirst",
                        contactIdentifiedButChannelUnknown
                                ? List.of(
                                        "appDetail.recommendation.steps.contactChannelUnknown.completeChannel",
                                        "appDetail.recommendation.steps.contactChannelUnknown.thenNudge"
                                )
                                : List.of(
                                        "appDetail.recommendation.steps.findContact.searchManually",
                                        "appDetail.recommendation.steps.findContact.addThenNudge"
                                ),
                        RecommendationTargetType.RECRUITER,
                        SuggestedMessageApproach.FIRST_CONTACT_MESSAGE,
                        null,
                        false,
                        false,
                        identifiedContact == null ? null : identifiedContact.getId(),
                        identifiedContact == null ? null : identifiedContact.getFullName(),
                        ApplicationActionPlanningService.POLICY_VERSION
                );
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
        ApplicationActionTimingStatus timingStatus = timingStatusResolver.resolve(recommendation, today);

        if (timingStatus == ApplicationActionTimingStatus.UPCOMING) {
            return buildResponse(
                    recommendation,
                    followUpContext,
                    RecommendationKind.WAIT,
                    "appDetail.recommendation.reason.wait",
                    "L'action est deja planifiee, mais sa fenetre n'est pas encore ouverte.",
                    "appDetail.recommendation.title.wait",
                    List.of(
                            "appDetail.recommendation.steps.wait.actionAlreadyPlanned",
                            "appDetail.recommendation.steps.wait.keepRhythm"
                    ),
                    SuggestedMessageApproach.WAIT_AND_MONITOR,
                    timingStatus
            );
        }

        return buildResponse(
                recommendation,
                followUpContext,
                mapRecommendationKind(recommendation.getActionType()),
                reasoningKey(recommendation),
                recommendation.getReasoningDetails() == null ? recommendation.getReasoningSummary() : recommendation.getReasoningDetails(),
                titleKey(recommendation),
                guidanceKeys(recommendation),
                resolveMessageApproach(recommendation),
                timingStatus
        );
    }

    private ApplicationRecommendationResponse buildResponse(
            ApplicationAction action,
            FollowUpFeasibilityContext followUpContext,
            RecommendationKind recommendationKind,
            String reasoningKey,
            String explanation,
            String titleKey,
            List<String> guidanceSteps,
            SuggestedMessageApproach messageApproach,
            ApplicationActionTimingStatus timingStatus
    ) {
        ApplicationContact targetContact = action.getTargetContact();
        return new ApplicationRecommendationResponse(
                recommendationKind,
                action.getActionType(),
                action.getRecommendedFor(),
                action.getRecommendedFrom(),
                action.getTargetDate(),
                action.getRecommendedUntil(),
                action.getChannel(),
                followUpContext.followUpFeasibility(),
                reasoningKey,
                explanation,
                false,
                null,
                titleKey,
                guidanceSteps,
                resolveTargetType(targetContact, action.getActionType()),
                messageApproach,
                timingStatus,
                isAvailableNow(action, timingStatus),
                canPrepareMessage(action, timingStatus),
                targetContact == null ? null : targetContact.getId(),
                targetContact == null ? null : targetContact.getFullName(),
                action.getSchedulingPolicyVersion()
        );
    }

    private ApplicationAction pickRecommendation(List<ApplicationAction> pendingActions, LocalDate today) {
        return pendingActions.stream()
                .sorted(Comparator
                        .comparingInt((ApplicationAction action) -> timingPriority(timingStatusResolver.resolve(action, today)))
                        .thenComparing(action -> action.getTargetDate() == null ? LocalDate.MAX : action.getTargetDate())
                        .thenComparing(action -> action.getRecommendedFor() == null ? LocalDate.MAX : action.getRecommendedFor())
                        .thenComparing(action -> action.getCreatedAt(), Comparator.nullsLast(Comparator.naturalOrder())))
                .findFirst()
                .orElseThrow();
    }

    private int timingPriority(ApplicationActionTimingStatus timingStatus) {
        return switch (timingStatus) {
            case OVERDUE -> 0;
            case DUE_TODAY -> 1;
            case WITHIN_WINDOW -> 2;
            case AVAILABLE -> 3;
            case UPCOMING -> 4;
            case BLOCKED -> 5;
            case DONE, SKIPPED, CANCELED -> 6;
        };
    }

    private RecommendationKind mapRecommendationKind(ApplicationActionType actionType) {
        return switch (actionType) {
            case FIND_CONTACT, SEND_CONNECTION_REQUEST -> RecommendationKind.CONTACT_PREP;
            case CHECK_PORTAL_STATUS -> RecommendationKind.PORTAL_CHECK;
            case SEND_NUDGE, NUDGE -> RecommendationKind.NUDGE;
            case FOLLOW_UP_1, FOLLOW_UP_2 -> RecommendationKind.FORMAL_FOLLOW_UP;
            case NOTE -> RecommendationKind.NO_ACTION;
        };
    }

    private boolean isContactChannelUnknown(ApplicationAction action) {
        return action.getActionType() == ApplicationActionType.FIND_CONTACT
                && "CONTACT_CHANNEL_UNKNOWN".equals(action.getReasoningCode());
    }

    private String titleKey(ApplicationAction action) {
        if (isContactChannelUnknown(action)) {
            return "appDetail.recommendation.title.contactChannelUnknown";
        }

        return switch (action.getActionType()) {
            case FIND_CONTACT -> "appDetail.recommendation.title.findContactFirst";
            case SEND_CONNECTION_REQUEST -> "appDetail.recommendation.title.connectionRequest";
            case SEND_NUDGE, NUDGE -> "appDetail.recommendation.title.nudge";
            case CHECK_PORTAL_STATUS -> "appDetail.recommendation.title.portalCheck";
            case FOLLOW_UP_1, FOLLOW_UP_2 -> "appDetail.recommendation.title.formalFollowUp";
            case NOTE -> "appDetail.recommendation.title.none";
        };
    }

    private String reasoningKey(ApplicationAction action) {
        if (isContactChannelUnknown(action)) {
            return "appDetail.recommendation.reason.contactChannelUnknown";
        }

        return switch (action.getActionType()) {
            case FIND_CONTACT -> "appDetail.recommendation.reason.findContactFirst";
            case SEND_CONNECTION_REQUEST -> "appDetail.recommendation.reason.connectionRequest";
            case SEND_NUDGE, NUDGE -> "appDetail.recommendation.reason.nudge";
            case CHECK_PORTAL_STATUS -> "appDetail.recommendation.reason.portalCheck";
            case FOLLOW_UP_1, FOLLOW_UP_2 -> "appDetail.recommendation.reason.formalFollowUp";
            case NOTE -> "appDetail.recommendation.reason.none";
        };
    }

    private List<String> guidanceKeys(ApplicationAction action) {
        if (isContactChannelUnknown(action)) {
            return List.of(
                    "appDetail.recommendation.steps.contactChannelUnknown.completeChannel",
                    "appDetail.recommendation.steps.contactChannelUnknown.thenNudge"
            );
        }

        return switch (action.getActionType()) {
            case FIND_CONTACT -> List.of(
                    "appDetail.recommendation.steps.findContact.searchManually",
                    "appDetail.recommendation.steps.findContact.addThenNudge"
            );
            case SEND_CONNECTION_REQUEST -> List.of(
                    "appDetail.recommendation.steps.connection.personalizeInvite",
                    "appDetail.recommendation.steps.connection.keepShort"
            );
            case SEND_NUDGE, NUDGE -> List.of(
                    "appDetail.recommendation.steps.nudge.directFollowUpNotBest",
                    "appDetail.recommendation.steps.nudge.useStoredManualContact"
            );
            case CHECK_PORTAL_STATUS -> List.of(
                    "appDetail.recommendation.steps.portal.reviewStatus",
                    "appDetail.recommendation.steps.portal.captureSignal"
            );
            case FOLLOW_UP_1, FOLLOW_UP_2 -> List.of(
                    "appDetail.recommendation.steps.formal.channelCredible",
                    "appDetail.recommendation.steps.formal.remindValue"
            );
            case NOTE -> List.of();
        };
    }

    private RecommendationTargetType resolveTargetType(
            ApplicationContact targetContact,
            ApplicationActionType actionType
    ) {
        if (targetContact != null && targetContact.getContactType() != null) {
            return switch (targetContact.getContactType()) {
                case RECRUITER -> RecommendationTargetType.RECRUITER;
                case HR -> RecommendationTargetType.HR;
                case HIRING_MANAGER -> RecommendationTargetType.HIRING_MANAGER;
                case REFERRER, OTHER -> RecommendationTargetType.TEAM_MEMBER;
            };
        }

        return switch (actionType) {
            case FIND_CONTACT, SEND_CONNECTION_REQUEST, SEND_NUDGE, NUDGE, FOLLOW_UP_1, FOLLOW_UP_2 ->
                    RecommendationTargetType.RECRUITER;
            case CHECK_PORTAL_STATUS, NOTE -> null;
        };
    }

    private SuggestedMessageApproach resolveMessageApproach(ApplicationAction action) {
        return switch (action.getActionType()) {
            case FIND_CONTACT, SEND_CONNECTION_REQUEST -> SuggestedMessageApproach.FIRST_CONTACT_MESSAGE;
            case SEND_NUDGE, NUDGE -> action.getChannel() == com.nextapply.applications.enums.ApplicationActionChannel.LINKEDIN
                    ? SuggestedMessageApproach.LINKEDIN_NUDGE
                    : SuggestedMessageApproach.EMAIL_NUDGE;
            case FOLLOW_UP_1, FOLLOW_UP_2 -> SuggestedMessageApproach.FOLLOW_UP_EMAIL;
            case CHECK_PORTAL_STATUS, NOTE -> SuggestedMessageApproach.WAIT_AND_MONITOR;
        };
    }

    private boolean isAvailableNow(ApplicationAction action, ApplicationActionTimingStatus timingStatus) {
        if (action.getStatus() != com.nextapply.applications.enums.ApplicationActionStatus.PENDING) {
            return false;
        }

        return switch (timingStatus) {
            case AVAILABLE, DUE_TODAY, WITHIN_WINDOW, OVERDUE -> true;
            case UPCOMING, BLOCKED, DONE, SKIPPED, CANCELED -> false;
        };
    }

    private boolean canPrepareMessage(ApplicationAction action, ApplicationActionTimingStatus timingStatus) {
        if (action.getStatus() != com.nextapply.applications.enums.ApplicationActionStatus.PENDING
                || timingStatus == ApplicationActionTimingStatus.BLOCKED) {
            return false;
        }

        return switch (action.getActionType()) {
            case SEND_CONNECTION_REQUEST, SEND_NUDGE, NUDGE, FOLLOW_UP_1, FOLLOW_UP_2 -> true;
            case FIND_CONTACT, CHECK_PORTAL_STATUS, NOTE -> false;
        };
    }
}

package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.reminder.ActionReminderService;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityContext;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityService;
import com.nextapply.applications.service.recommendation.FormalFollowUpSchedulingPolicy;
import com.nextapply.applications.service.recommendation.NudgeSchedulingPolicy;
import com.nextapply.applications.service.recommendation.WorkingDayService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ApplicationActionPlanningService {

    public static final String POLICY_VERSION = "adaptive-follow-up-v1";

    private static final Set<ApplicationActionType> MANAGED_ACTION_TYPES = EnumSet.of(
            ApplicationActionType.FIND_CONTACT,
            ApplicationActionType.SEND_CONNECTION_REQUEST,
            ApplicationActionType.SEND_NUDGE,
            ApplicationActionType.CHECK_PORTAL_STATUS,
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionType.FOLLOW_UP_2,
            ApplicationActionType.NUDGE
    );

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final FollowUpFeasibilityService followUpFeasibilityService;
    private final FormalFollowUpSchedulingPolicy formalFollowUpSchedulingPolicy;
    private final NudgeSchedulingPolicy nudgeSchedulingPolicy;
    private final CollisionPolicy collisionPolicy;
    private final WorkingDayService workingDayService;
    private final FutureActionCancellationService futureActionCancellationService;
    private final ActionReminderService actionReminderService;

    @Transactional
    public void reconcileActiveApplications(User currentUser) {
        applicationRepository.findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(currentUser, false)
                .forEach(this::reconcile);
    }

    @Transactional
    public void reconcile(Application application) {
        if (application == null || application.getId() == null) {
            return;
        }

        Application lockedApplication = applicationRepository.findByIdForUpdate(application.getId())
                .orElse(application);
        List<ApplicationAction> timeline = new ArrayList<>(
                actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(lockedApplication)
        );

        Optional<String> blockingReason = findBlockingReasonKey(lockedApplication);
        if (blockingReason.isPresent()) {
            cancelManagedPendingActions(lockedApplication, blockingReason.get());
            return;
        }

        FollowUpFeasibilityContext followUpContext = followUpFeasibilityService.resolve(lockedApplication);
        PlanningSignals signals = resolveSignals(lockedApplication, followUpContext);
        List<PlannedActionDraft> desiredActions = buildDesiredActions(lockedApplication, timeline, followUpContext, signals);

        for (ApplicationActionType managedType : MANAGED_ACTION_TYPES) {
            PlannedActionDraft draft = desiredActions.stream()
                    .filter(candidate -> candidate.actionType() == managedType)
                    .findFirst()
                    .orElse(null);

            if (draft == null) {
                futureActionCancellationService.cancelPendingActionsByType(
                        lockedApplication,
                        managedType,
                        "Adaptive planning no longer keeps this action in the active plan."
                );
                continue;
            }

            upsertPendingAction(lockedApplication, draft);
        }

        futureActionCancellationService.cancelPendingActionsByType(
                lockedApplication,
                ApplicationActionType.NUDGE,
                "Legacy NUDGE action was replaced by adaptive SEND_NUDGE planning."
        );
    }

    @Transactional
    public void reconcile(UUID applicationId) {
        if (applicationId == null) {
            return;
        }

        applicationRepository.findById(applicationId).ifPresent(this::reconcile);
    }

    public Optional<String> findBlockingReasonKey(Application application) {
        if (application == null) {
            return Optional.empty();
        }

        if (application.isArchived()) {
            return Optional.of("appDetail.recommendation.blocking.archived");
        }

        if (application.isDoNotFollowUp()) {
            return Optional.of("appDetail.recommendation.blocking.doNotFollowUp");
        }

        if (application.getResponseReceivedAt() != null && application.getNextExpectedContactDate() == null) {
            return Optional.of("appDetail.recommendation.blocking.responsePendingEvaluation");
        }

        ApplicationStatus status = application.getCurrentStatus();
        if (status == null) {
            return Optional.empty();
        }

        return switch (status) {
            case REJECTED -> Optional.of("appDetail.recommendation.blocking.statusRejected");
            case HIRED -> Optional.of("appDetail.recommendation.blocking.statusHired");
            case INTERVIEW -> Optional.of("appDetail.recommendation.blocking.statusInterview");
            case TECHNICAL_TEST -> Optional.of("appDetail.recommendation.blocking.statusTechnicalTest");
            default -> Optional.empty();
        };
    }

    private PlanningSignals resolveSignals(Application application, FollowUpFeasibilityContext followUpContext) {
        ApplicationChannel applicationChannel = application.getApplicationChannel() == null
                ? ApplicationChannel.UNKNOWN
                : application.getApplicationChannel();
        boolean directEmailPossible = applicationChannel == ApplicationChannel.DIRECT_EMAIL
                || followUpContext.hasKnownRecruiterEmail()
                || followUpContext.hasEmailContact();
        boolean linkedinPossible = applicationChannel == ApplicationChannel.LINKEDIN_DIRECT_MESSAGE
                || followUpContext.hasKnownRecruiterLinkedin()
                || followUpContext.hasReachableLinkedinContact();
        boolean linkedinConnectionPossible = followUpContext.connectionRequestContact() != null;
        LocalDate effectiveDate = normalizeWorkingDay(application.getEffectiveApplicationDate());
        LocalDate currentWorkingDate = normalizeWorkingDay(LocalDate.now());
        LocalDate contactAllowedFrom = application.getDoNotContactBefore() == null
                ? effectiveDate
                : normalizeWorkingDay(maxDate(effectiveDate, application.getDoNotContactBefore()));
        LocalDate responseFloor = resolveResponseFloor(application, effectiveDate);
        LocalDate formalAllowedFrom = responseFloor == null
                ? contactAllowedFrom
                : normalizeWorkingDay(maxDate(contactAllowedFrom, responseFloor));
        LocalDate portalReviewFrom = responseFloor == null
                ? contactAllowedFrom
                : normalizeWorkingDay(maxDate(contactAllowedFrom, responseFloor));

        return new PlanningSignals(
                resolveProcessSpeed(application),
                applicationChannel,
                applicationChannel.isPortalLike() || applicationChannel == ApplicationChannel.LINKEDIN_EASY_APPLY,
                directEmailPossible,
                linkedinPossible,
                linkedinConnectionPossible,
                application.isExplicitContactInvitation(),
                isExplicitVerySlow(application),
                currentWorkingDate,
                contactAllowedFrom,
                formalAllowedFrom,
                portalReviewFrom
        );
    }

    private List<PlannedActionDraft> buildDesiredActions(
            Application application,
            List<ApplicationAction> timeline,
            FollowUpFeasibilityContext followUpContext,
            PlanningSignals signals
    ) {
        List<PlannedActionDraft> desired = new ArrayList<>();

        boolean hasUsedFollowUp1 = hasConsumedAction(timeline, ApplicationActionType.FOLLOW_UP_1);
        boolean hasUsedFollowUp2 = hasConsumedAction(timeline, ApplicationActionType.FOLLOW_UP_2);
        boolean hasUsedConnectionRequest = hasConsumedAction(timeline, ApplicationActionType.SEND_CONNECTION_REQUEST);
        boolean hasUsedNudge = hasConsumedAction(timeline, ApplicationActionType.SEND_NUDGE)
                || hasConsumedAction(timeline, ApplicationActionType.NUDGE);
        boolean hasUsedFindContact = hasConsumedAction(timeline, ApplicationActionType.FIND_CONTACT);
        boolean hasAnyHumanContact = signals.directEmailPossible()
                || signals.linkedinPossible()
                || signals.linkedinConnectionPossible()
                || followUpContext.hasPendingLinkedinConnection();

        if (application.isEmployerSaysNoFollowUp()) {
            if (signals.portalLike()) {
                desired.add(buildPortalCheckDraft(signals, true));
            }
            return desired;
        }

        // Once the user has resolved (done/skipped/canceled) a FIND_CONTACT action, don't keep
        // re-nominating it on every reconcile just because reachability is still false -
        // otherwise marking it done immediately spawns a fresh pending action (see other managed
        // types above, which are all guarded the same way via hasConsumedAction).
        if (!hasAnyHumanContact && !hasUsedFindContact) {
            desired.add(buildFindContactDraft(application, signals, followUpContext));
        }

        if (signals.linkedinConnectionPossible()
                && !signals.directEmailPossible()
                && !hasUsedConnectionRequest
                && !followUpContext.hasPendingLinkedinConnection()) {
            ApplicationContact targetContact = followUpContext.connectionRequestContact();
            if (targetContact != null) {
                desired.add(buildConnectionRequestDraft(signals, targetContact));
            }
        }

        if (shouldRecommendNudge(application, signals, followUpContext, hasUsedConnectionRequest, hasUsedNudge)) {
            desired.add(buildNudgeDraft(application, signals, followUpContext));
        }

        if (signals.directEmailPossible() && !hasUsedFollowUp1) {
            desired.add(buildFollowUp1Draft(application, signals, followUpContext));
        }

        if (signals.directEmailPossible() && hasCompletedAction(timeline, ApplicationActionType.FOLLOW_UP_1) && !hasUsedFollowUp2) {
            desired.add(buildFollowUp2Draft(application, signals, followUpContext, timeline));
        }

        if (signals.portalLike() && !signals.directEmailPossible()) {
            desired.add(buildPortalCheckDraft(signals, false));
        }

        return collisionPolicy.resolve(desired);
    }

    private PlannedActionDraft buildFindContactDraft(
            Application application,
            PlanningSignals signals,
            FollowUpFeasibilityContext followUpContext
    ) {
        PlanningWindow window = new PlanningWindow(
                signals.contactAllowedFrom(),
                signals.contactAllowedFrom(),
                workingDayService.addWorkingDays(signals.contactAllowedFrom(), 2)
        );

        // A contact already exists but none of its channels (LinkedIn/email) are usable yet -
        // this is a different, softer situation than "no contact at all": don't ask the user to
        // find someone they've already found, ask them to say how to reach that person instead.
        if (followUpContext.hasStoredContacts()) {
            ApplicationContact identifiedContact = followUpContext.contacts().stream().findFirst().orElse(null);
            return new PlannedActionDraft(
                    ApplicationActionType.FIND_CONTACT,
                    window,
                    null,
                    ApplicationActionReminderMode.IN_APP_ONLY,
                    identifiedContact,
                    "CONTACT_CHANNEL_UNKNOWN",
                    "Contact identifie, canal de contact a preciser.",
                    "Un contact est deja enregistre pour cette candidature, mais aucun canal de relance (LinkedIn ou email) n'est encore renseigne. Complete son canal de contact pour debloquer la suite.",
                    POLICY_VERSION,
                    null
            );
        }

        return new PlannedActionDraft(
                ApplicationActionType.FIND_CONTACT,
                window,
                null,
                ApplicationActionReminderMode.IN_APP_ONLY,
                null,
                "CONTACT_SEARCH_REQUIRED",
                "Identifier un contact humain avant toute relance directe.",
                "Aucun email ni profil LinkedIn exploitable n'est disponible pour cette candidature. La prochaine etape utile consiste a trouver un contact humain credible avant d'envoyer un message.",
                POLICY_VERSION,
                null
        );
    }

    private PlannedActionDraft buildConnectionRequestDraft(PlanningSignals signals, ApplicationContact targetContact) {
        PlanningWindow window = nudgeSchedulingPolicy.connectionRequestWindow(
                signals.processSpeed(),
                signals.contactAllowedFrom(),
                resolveContactAvailabilityDate(targetContact, ApplicationActionChannel.LINKEDIN, signals.currentWorkingDate()),
                signals.explicitContactInvitation(),
                signals.currentWorkingDate()
        );
        return new PlannedActionDraft(
                ApplicationActionType.SEND_CONNECTION_REQUEST,
                window,
                ApplicationActionChannel.LINKEDIN,
                ApplicationActionReminderMode.NORMAL,
                targetContact,
                signals.explicitContactInvitation() ? "EXPLICIT_CONTACT_INVITATION_CONNECTION" : "LINKEDIN_CONNECTION_FIRST",
                "Creer d'abord un point d'entree LinkedIn avant la relance.",
                "Le canal direct le plus credible pour l'instant est LinkedIn. La demande de connexion est privilegiee avant un nudge plus explicite.",
                POLICY_VERSION,
                null
        );
    }

    private PlannedActionDraft buildNudgeDraft(
            Application application,
            PlanningSignals signals,
            FollowUpFeasibilityContext followUpContext
    ) {
        ApplicationActionChannel channel = followUpContext.hasReachableLinkedinContact()
                ? ApplicationActionChannel.LINKEDIN
                : ApplicationActionChannel.EMAIL;
        ApplicationContact targetContact = channel == ApplicationActionChannel.LINKEDIN
                ? followUpContext.nudgeContact()
                : (followUpContext.formalFollowUpContact() != null
                ? followUpContext.formalFollowUpContact()
                : followUpContext.nudgeContact());
        PlanningWindow window = nudgeSchedulingPolicy.nudgeWindow(
                signals.processSpeed(),
                signals.contactAllowedFrom(),
                resolveContactAvailabilityDate(targetContact, channel, signals.currentWorkingDate()),
                signals.explicitContactInvitation(),
                targetContact,
                signals.currentWorkingDate()
        );
        return new PlannedActionDraft(
                ApplicationActionType.SEND_NUDGE,
                window,
                channel,
                ApplicationActionReminderMode.NORMAL,
                targetContact,
                signals.explicitContactInvitation() ? "EXPLICIT_CONTACT_INVITATION_NUDGE" : "DIRECT_NUDGE_AVAILABLE",
                "Envoyer un message court pour relancer le processus.",
                buildNudgeDetails(application, channel),
                POLICY_VERSION,
                null
        );
    }

    private PlannedActionDraft buildFollowUp1Draft(
            Application application,
            PlanningSignals signals,
            FollowUpFeasibilityContext followUpContext
    ) {
        PlanningWindow priorityWindow = resolvePriorityFollowUp1Window(application, signals);
        PlanningWindow window = priorityWindow == null
                ? formalFollowUpSchedulingPolicy.followUp1Window(
                signals.processSpeed(),
                signals.applicationChannel(),
                signals.contactAllowedFrom(),
                signals.explicitVerySlow()
        )
                : priorityWindow;
        return new PlannedActionDraft(
                ApplicationActionType.FOLLOW_UP_1,
                window,
                ApplicationActionChannel.EMAIL,
                ApplicationActionReminderMode.NORMAL,
                followUpContext.formalFollowUpContact(),
                "FORMAL_FOLLOW_UP_1",
                "Programmer une premiere relance email credibilisee.",
                "Le dossier dispose d'un canal email credible. La relance 1 est planifiee apres le delai raisonnable attendu pour ce type de process.",
                POLICY_VERSION,
                null
        );
    }

    private PlannedActionDraft buildFollowUp2Draft(
            Application application,
            PlanningSignals signals,
            FollowUpFeasibilityContext followUpContext,
            List<ApplicationAction> timeline
    ) {
        LocalDate baseDate = timeline.stream()
                .filter(action -> action.getActionType() == ApplicationActionType.FOLLOW_UP_1)
                .filter(action -> action.getCompletedAt() != null)
                .map(action -> toLocalDate(action.getCompletedAt()))
                .max(LocalDate::compareTo)
                .orElse(signals.formalAllowedFrom());
        PlanningWindow window = formalFollowUpSchedulingPolicy.shiftWindowOnOrAfter(
                formalFollowUpSchedulingPolicy.followUp2Window(baseDate),
                signals.formalAllowedFrom()
        );
        return new PlannedActionDraft(
                ApplicationActionType.FOLLOW_UP_2,
                window,
                ApplicationActionChannel.EMAIL,
                ApplicationActionReminderMode.REINFORCED,
                followUpContext.formalFollowUpContact(),
                "FORMAL_FOLLOW_UP_2",
                "Planifier une seconde relance plus insistante mais toujours propre.",
                "La premiere relance a deja ete faite. Si aucune reponse exploitable n'est arrivee, une seconde relance email peut etre tentee dans une fenetre plus resserree.",
                POLICY_VERSION,
                null
        );
    }

    private PlannedActionDraft buildPortalCheckDraft(PlanningSignals signals, boolean employerNoFollowUp) {
        PlanningWindow window = formalFollowUpSchedulingPolicy.portalReviewWindow(
                signals.processSpeed(),
                signals.portalReviewFrom()
        );
        return new PlannedActionDraft(
                ApplicationActionType.CHECK_PORTAL_STATUS,
                window,
                null,
                ApplicationActionReminderMode.IN_APP_ONLY,
                null,
                employerNoFollowUp ? "PORTAL_STATUS_CHECK_EMPLOYER_NO_FOLLOW_UP" : "PORTAL_STATUS_CHECK",
                employerNoFollowUp
                        ? "Verifier le portail sans relancer directement l'employeur."
                        : "Verifier le portail si aucun canal humain n'est exploitable.",
                employerNoFollowUp
                        ? "L'employeur indique de ne pas relancer directement. Le seul geste encore pertinent est une verification ponctuelle du portail ou de l'espace candidat."
                        : "Aucun canal de relance directe n'est suffisamment fiable. Le meilleur prochain geste est donc une verification du statut sur le portail ou l'espace candidat.",
                POLICY_VERSION,
                null
        );
    }

    private boolean shouldRecommendNudge(
            Application application,
            PlanningSignals signals,
            FollowUpFeasibilityContext followUpContext,
            boolean hasUsedConnectionRequest,
            boolean hasUsedNudge
    ) {
        if (hasUsedNudge) {
            return false;
        }

        if (followUpContext.nudgeContact() == null && followUpContext.formalFollowUpContact() == null) {
            return false;
        }

        if (followUpContext.hasPendingLinkedinConnection()) {
            return false;
        }

        if (signals.applicationChannel() == ApplicationChannel.LINKEDIN_DIRECT_MESSAGE) {
            return false;
        }

        if (signals.linkedinPossible() && !signals.directEmailPossible()) {
            return hasUsedConnectionRequest || application.isExplicitContactInvitation();
        }

        return signals.directEmailPossible() && signals.applicationChannel() == ApplicationChannel.LINKEDIN_EASY_APPLY;
    }

    private ApplicationAction upsertPendingAction(Application application, PlannedActionDraft draft) {
        List<ApplicationAction> pendingActions = actionRepository
                .findAllByApplicationAndActionTypeInAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        relatedTypes(draft.actionType()),
                        ApplicationActionStatus.PENDING
                );

        ApplicationAction action = pendingActions.isEmpty() ? new ApplicationAction() : pendingActions.getFirst();
        action.setApplication(application);
        action.setActionType(draft.actionType());
        action.setStatus(ApplicationActionStatus.PENDING);
        action.setChannel(draft.channel());
        action.setTargetContact(draft.targetContact());
        action.setReasoningCode(draft.reasoningCode());
        action.setReasoningSummary(draft.reasoningSummary());
        action.setReasoningDetails(draft.reasoningDetails());
        action.setSchedulingPolicyVersion(draft.schedulingPolicyVersion());
        action.setBlockedReason(draft.blockedReason());
        action.setReminderMode(draft.reminderMode());
        action.setCompletedAt(null);
        action.setSkippedAt(null);
        action.setCanceledAt(null);
        action.setCanceledByRule(false);

        PlanningWindow appliedWindow = draft.window();
        if (action.isManuallyRescheduled() && action.getTargetDate() != null) {
            appliedWindow = new PlanningWindow(
                    action.getRecommendedFrom() == null ? action.getTargetDate() : action.getRecommendedFrom(),
                    action.getTargetDate(),
                    action.getRecommendedUntil() == null ? action.getTargetDate() : action.getRecommendedUntil()
            );
        }

        action.setRecommendedFrom(appliedWindow.recommendedFrom());
        action.setTargetDate(appliedWindow.targetDate());
        action.setRecommendedUntil(appliedWindow.recommendedUntil());
        action.setRecommendedFor(appliedWindow.targetDate());

        ApplicationAction savedAction = actionRepository.saveAndFlush(action);
        actionReminderService.syncRemindersForAction(savedAction);
        pendingActions.stream()
                .skip(1)
                .forEach(duplicate -> futureActionCancellationService.cancelPendingAction(
                        duplicate,
                        "A newer adaptive planning decision replaced this pending action."
                ));

        return savedAction;
    }

    private Collection<ApplicationActionType> relatedTypes(ApplicationActionType actionType) {
        if (actionType == ApplicationActionType.SEND_NUDGE) {
            return List.of(ApplicationActionType.SEND_NUDGE, ApplicationActionType.NUDGE);
        }

        return List.of(actionType);
    }

    private void cancelManagedPendingActions(Application application, String reason) {
        MANAGED_ACTION_TYPES.forEach(actionType ->
                futureActionCancellationService.cancelPendingActionsByType(application, actionType, reason)
        );
    }

    private ApplicationProcessSpeed resolveProcessSpeed(Application application) {
        if (application.getProcessSpeed() != null) {
            return application.getProcessSpeed();
        }

        if (application.isUrgentRecruitment()) {
            return ApplicationProcessSpeed.FAST;
        }

        if (application.getEmployerResponseDelayDays() != null) {
            if (application.getEmployerResponseDelayDays() <= 4) {
                return ApplicationProcessSpeed.FAST;
            }
            if (application.getEmployerResponseDelayDays() >= 10) {
                return ApplicationProcessSpeed.SLOW;
            }
        }

        ApplicationCompanyType companyType = ApplicationCompanyType.fromStoredValue(application.getCompanyType());
        if (companyType == null) {
            return ApplicationProcessSpeed.UNKNOWN;
        }

        return switch (companyType) {
            case STARTUP, RECRUITMENT_AGENCY -> ApplicationProcessSpeed.FAST;
            case PME, ESN -> ApplicationProcessSpeed.STANDARD;
            case BANK_INSURANCE, LARGE_COMPANY -> ApplicationProcessSpeed.SLOW;
            case OTHER -> ApplicationProcessSpeed.UNKNOWN;
        };
    }

    private LocalDate resolveResponseFloor(Application application, LocalDate effectiveDate) {
        if (application.getResponseReceivedAt() != null && application.getNextExpectedContactDate() != null) {
            return firstWorkingDayAfter(application.getNextExpectedContactDate());
        }

        if (application.getApplicationClosingDate() != null && !application.isRollingRecruitment()) {
            return firstWorkingDayAfter(application.getApplicationClosingDate());
        }

        if (application.getEmployerExpectedResponseDate() != null) {
            return firstWorkingDayAfter(application.getEmployerExpectedResponseDate());
        }

        if (application.getEmployerResponseDelayDays() != null) {
            return workingDayService.addWorkingDays(effectiveDate, Math.max(0, application.getEmployerResponseDelayDays()));
        }

        return effectiveDate;
    }

    private LocalDate normalizeWorkingDay(LocalDate date) {
        return workingDayService.nextWorkingDayOnOrAfter(date);
    }

    private LocalDate firstWorkingDayAfter(LocalDate date) {
        if (date == null) {
            return null;
        }
        return workingDayService.nextWorkingDayOnOrAfter(date.plusDays(1));
    }

    private LocalDate maxDate(LocalDate left, LocalDate right) {
        if (left == null) {
            return right;
        }

        if (right == null) {
            return left;
        }

        return left.isAfter(right) ? left : right;
    }

    private boolean hasConsumedAction(List<ApplicationAction> actions, ApplicationActionType actionType) {
        return actions.stream()
                .filter(action -> action.getActionType() == actionType)
                .anyMatch(action -> switch (action.getStatus()) {
                    case DONE, SKIPPED -> true;
                    case CANCELED -> !action.isCanceledByRule();
                    case PENDING -> false;
                });
    }

    private boolean hasCompletedAction(List<ApplicationAction> actions, ApplicationActionType actionType) {
        return actions.stream()
                .filter(action -> action.getActionType() == actionType)
                .anyMatch(action -> action.getStatus() == ApplicationActionStatus.DONE);
    }

    private PlanningWindow resolvePriorityFollowUp1Window(Application application, PlanningSignals signals) {
        if (application.getApplicationClosingDate() != null && !application.isRollingRecruitment()) {
            PlanningWindow closingWindow = new PlanningWindow(
                    firstWorkingDayAfter(application.getApplicationClosingDate()),
                    workingDayService.addWorkingDays(firstWorkingDayAfter(application.getApplicationClosingDate()), 1),
                    workingDayService.addWorkingDays(firstWorkingDayAfter(application.getApplicationClosingDate()), 2)
            );
            return formalFollowUpSchedulingPolicy.shiftWindowOnOrAfter(closingWindow, signals.contactAllowedFrom());
        }

        LocalDate nextContactFloor = null;
        if (application.getResponseReceivedAt() != null && application.getNextExpectedContactDate() != null) {
            nextContactFloor = firstWorkingDayAfter(application.getNextExpectedContactDate());
        } else if (application.getEmployerExpectedResponseDate() != null) {
            nextContactFloor = firstWorkingDayAfter(application.getEmployerExpectedResponseDate());
        }
        if (nextContactFloor != null) {
            PlanningWindow expectedResponseWindow = new PlanningWindow(
                    nextContactFloor,
                    nextContactFloor,
                    workingDayService.addWorkingDays(nextContactFloor, 2)
            );
            return formalFollowUpSchedulingPolicy.shiftWindowOnOrAfter(expectedResponseWindow, signals.contactAllowedFrom());
        }

        return null;
    }

    private boolean isExplicitVerySlow(Application application) {
        return application.getEmployerResponseDelayDays() != null && application.getEmployerResponseDelayDays() >= 15;
    }

    private LocalDate resolveContactAvailabilityDate(
            ApplicationContact contact,
            ApplicationActionChannel channel,
            LocalDate currentWorkingDate
    ) {
        if (contact == null) {
            return currentWorkingDate;
        }

        LocalDate availableDate = maxDate(currentWorkingDate, toLocalDate(contact.getCreatedAt()));
        if (channel == ApplicationActionChannel.EMAIL) {
            return availableDate;
        }

        if (contact.getConnectedAt() != null) {
            return maxDate(availableDate, toLocalDate(contact.getConnectedAt()));
        }

        if (contact.getConnectionRequestedAt() != null) {
            return maxDate(availableDate, toLocalDate(contact.getConnectionRequestedAt()));
        }

        return availableDate;
    }

    private LocalDate toLocalDate(Instant instant) {
        if (instant == null) {
            return null;
        }
        return instant.atZone(java.time.ZoneOffset.UTC).toLocalDate();
    }

    private String buildNudgeDetails(Application application, ApplicationActionChannel channel) {
        String channelLabel = channel == ApplicationActionChannel.LINKEDIN ? "LinkedIn" : "email";
        return "Le contexte permet un rappel bref via " + channelLabel
                + ". Cette action est placee avant une relance plus formelle pour maintenir le dossier vivant sans sur-solliciter l'employeur.";
    }
}

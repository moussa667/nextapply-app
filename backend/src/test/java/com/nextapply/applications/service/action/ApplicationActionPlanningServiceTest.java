package com.nextapply.applications.service.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityContext;
import com.nextapply.applications.service.recommendation.FollowUpFeasibilityService;
import com.nextapply.applications.service.recommendation.FormalFollowUpSchedulingPolicy;
import com.nextapply.applications.service.recommendation.NudgeSchedulingPolicy;
import com.nextapply.applications.service.recommendation.WorkingDayService;
import com.nextapply.applications.service.reminder.ActionReminderService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ApplicationActionPlanningServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private FollowUpFeasibilityService followUpFeasibilityService;

    @Mock
    private FutureActionCancellationService futureActionCancellationService;

    @Mock
    private ActionReminderService actionReminderService;

    private ApplicationActionPlanningService planningService;

    @BeforeEach
    void setUp() {
        WorkingDayService workingDayService = new WorkingDayService();
        planningService = new ApplicationActionPlanningService(
                applicationRepository,
                actionRepository,
                followUpFeasibilityService,
                new FormalFollowUpSchedulingPolicy(workingDayService),
                new NudgeSchedulingPolicy(workingDayService),
                new CollisionPolicy(workingDayService),
                workingDayService,
                futureActionCancellationService,
                actionReminderService
        );

        lenient().when(actionRepository.findAllByApplicationAndActionTypeInAndStatusOrderByRecommendedForAscCreatedAtAsc(
                any(Application.class),
                anyCollection(),
                eq(ApplicationActionStatus.PENDING)
        )).thenReturn(List.of());
        when(actionRepository.saveAndFlush(any(ApplicationAction.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void reconcileSchedulesFollowUp1AfterClosingDateWithoutReapplyingGenericPolicy() {
        Application application = baseApplication(ApplicationChannel.DIRECT_EMAIL);
        application.setApplicationClosingDate(LocalDate.of(2026, 8, 21));
        ApplicationContact recruiter = emailContact();

        mockTimeline(application, List.of(), directEmailContext(application.getApplicationChannel(), recruiter));

        planningService.reconcile(application);

        ApplicationAction followUp1 = savedActionOfType(ApplicationActionType.FOLLOW_UP_1);
        assertEquals(LocalDate.of(2026, 8, 24), followUp1.getRecommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 25), followUp1.getTargetDate());
        assertEquals(LocalDate.of(2026, 8, 26), followUp1.getRecommendedUntil());
    }

    @Test
    void reconcileSchedulesFollowUp1OnFirstWorkingDayAfterEmployerExpectedResponseDate() {
        Application application = baseApplication(ApplicationChannel.DIRECT_EMAIL);
        application.setEmployerExpectedResponseDate(LocalDate.of(2026, 8, 21));
        ApplicationContact recruiter = emailContact();

        mockTimeline(application, List.of(), directEmailContext(application.getApplicationChannel(), recruiter));

        planningService.reconcile(application);

        ApplicationAction followUp1 = savedActionOfType(ApplicationActionType.FOLLOW_UP_1);
        assertEquals(LocalDate.of(2026, 8, 24), followUp1.getRecommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 24), followUp1.getTargetDate());
        assertEquals(LocalDate.of(2026, 8, 26), followUp1.getRecommendedUntil());
    }

    @Test
    void reconcileSchedulesFollowUp2FromCompletedFollowUp1AndDefersPastNextExpectedContactDate() {
        Application application = baseApplication(ApplicationChannel.DIRECT_EMAIL);
        application.setResponseReceivedAt(Instant.parse("2026-08-13T09:00:00Z"));
        application.setNextExpectedContactDate(LocalDate.of(2026, 8, 21));
        ApplicationContact recruiter = emailContact();

        ApplicationAction followUp1Done = new ApplicationAction();
        followUp1Done.setApplication(application);
        followUp1Done.setActionType(ApplicationActionType.FOLLOW_UP_1);
        followUp1Done.setStatus(ApplicationActionStatus.DONE);
        followUp1Done.setCompletedAt(Instant.parse("2026-08-12T15:00:00Z"));

        mockTimeline(
                application,
                List.of(followUp1Done),
                directEmailContext(application.getApplicationChannel(), recruiter)
        );

        planningService.reconcile(application);

        ApplicationAction followUp2 = savedActionOfType(ApplicationActionType.FOLLOW_UP_2);
        assertEquals(LocalDate.of(2026, 8, 24), followUp2.getRecommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 25), followUp2.getTargetDate());
        assertEquals(LocalDate.of(2026, 8, 26), followUp2.getRecommendedUntil());
    }

    @Test
    void reconcileDoesNotScheduleNudgeWhileLinkedinInvitationIsPending() {
        Application application = baseApplication(ApplicationChannel.LINKEDIN_EASY_APPLY);
        ApplicationContact pendingContact = linkedinContact(ApplicationContactConnectionStatus.REQUEST_PENDING);

        mockTimeline(application, List.of(), new FollowUpFeasibilityContext(
                application.getApplicationChannel(),
                FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL,
                true,
                false,
                false,
                false,
                false,
                true,
                false,
                true,
                null,
                pendingContact,
                null,
                List.of(pendingContact)
        ));

        planningService.reconcile(application);

        List<ApplicationAction> savedActions = savedActions();
        assertFalse(savedActions.stream().anyMatch(action -> action.getActionType() == ApplicationActionType.SEND_NUDGE));
        assertFalse(savedActions.stream().anyMatch(action -> action.getActionType() == ApplicationActionType.SEND_CONNECTION_REQUEST));
        assertTrue(savedActions.stream().anyMatch(action -> action.getActionType() == ApplicationActionType.CHECK_PORTAL_STATUS));
    }

    @Test
    void reconcileSchedulesConnectionRequestForNotConnectedLinkedinContact() {
        Application application = baseApplication(ApplicationChannel.LINKEDIN_EASY_APPLY);
        ApplicationContact prospect = linkedinContact(ApplicationContactConnectionStatus.NOT_CONNECTED);

        mockTimeline(application, List.of(), new FollowUpFeasibilityContext(
                application.getApplicationChannel(),
                FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL,
                true,
                false,
                false,
                false,
                false,
                true,
                false,
                false,
                null,
                null,
                prospect,
                List.of(prospect)
        ));

        planningService.reconcile(application);

        ApplicationAction connectionRequest = savedActionOfType(ApplicationActionType.SEND_CONNECTION_REQUEST);
        assertEquals(LocalDate.of(2026, 8, 10), connectionRequest.getTargetDate());
        assertEquals("LINKEDIN_CONNECTION_FIRST", connectionRequest.getReasoningCode());
        assertNotNull(connectionRequest.getTargetContact());
    }

    @Test
    void reconcileUsesContactIdentifiedReasonWhenAStoredContactHasNoUsableChannel() {
        Application application = baseApplication(ApplicationChannel.COMPANY_WEBSITE);
        ApplicationContact unreachableContact = new ApplicationContact();
        unreachableContact.setContactType(ApplicationContactType.RECRUITER);
        unreachableContact.setCreatedAt(Instant.parse("2026-08-07T09:00:00Z"));

        mockTimeline(application, List.of(), noReachableContactContext(List.of(unreachableContact)));

        planningService.reconcile(application);

        ApplicationAction findContact = savedActionOfType(ApplicationActionType.FIND_CONTACT);
        assertNotNull(findContact);
        assertEquals("CONTACT_CHANNEL_UNKNOWN", findContact.getReasoningCode());
        assertEquals(unreachableContact, findContact.getTargetContact());
    }

    @Test
    void reconcileUsesSearchRequiredReasonWhenNoContactExistsAtAll() {
        Application application = baseApplication(ApplicationChannel.COMPANY_WEBSITE);

        mockTimeline(application, List.of(), noReachableContactContext(List.of()));

        planningService.reconcile(application);

        ApplicationAction findContact = savedActionOfType(ApplicationActionType.FIND_CONTACT);
        assertNotNull(findContact);
        assertEquals("CONTACT_SEARCH_REQUIRED", findContact.getReasoningCode());
        assertNull(findContact.getTargetContact());
    }

    @Test
    void reconcileDoesNotRecreateFindContactActionAfterItWasMarkedDone() {
        Application application = baseApplication(ApplicationChannel.COMPANY_WEBSITE);
        ApplicationContact unreachableContact = new ApplicationContact();
        unreachableContact.setContactType(ApplicationContactType.RECRUITER);
        unreachableContact.setCreatedAt(Instant.parse("2026-08-07T09:00:00Z"));

        ApplicationAction findContactDone = new ApplicationAction();
        findContactDone.setApplication(application);
        findContactDone.setActionType(ApplicationActionType.FIND_CONTACT);
        findContactDone.setStatus(ApplicationActionStatus.DONE);
        findContactDone.setCompletedAt(Instant.parse("2026-08-10T09:00:00Z"));

        // The added contact still has no email/LinkedIn, so reachability is still false -
        // this reproduces reconcile() running right after markDone() persists the DONE row.
        mockTimeline(application, List.of(findContactDone), noReachableContactContext(List.of(unreachableContact)));

        planningService.reconcile(application);

        assertFalse(
                savedActions().stream().anyMatch(action -> action.getActionType() == ApplicationActionType.FIND_CONTACT),
                "reconcile() must not spawn a new pending FIND_CONTACT action once the existing one was already resolved"
        );
    }

    private FollowUpFeasibilityContext noReachableContactContext(List<ApplicationContact> contacts) {
        return new FollowUpFeasibilityContext(
                ApplicationChannel.COMPANY_WEBSITE,
                FollowUpFeasibility.NO_DIRECT_FOLLOW_UP_CHANNEL,
                !contacts.isEmpty(),
                false,
                false,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                contacts
        );
    }

    @Test
    void reconcilePreservesPreparedMessageSnapshotsOnExistingPendingAction() {
        Application application = baseApplication(ApplicationChannel.DIRECT_EMAIL);
        ApplicationContact recruiter = emailContact();

        ApplicationAction existingPendingFollowUp = new ApplicationAction();
        existingPendingFollowUp.setId(UUID.randomUUID());
        existingPendingFollowUp.setApplication(application);
        existingPendingFollowUp.setActionType(ApplicationActionType.FOLLOW_UP_1);
        existingPendingFollowUp.setStatus(ApplicationActionStatus.PENDING);
        existingPendingFollowUp.setUsedMessageTemplateId(UUID.randomUUID());
        existingPendingFollowUp.setMessageSubjectSnapshot("Relance courte");
        existingPendingFollowUp.setMessageBodySnapshot("Bonjour, je me permets de revenir vers vous.");

        mockTimeline(application, List.of(existingPendingFollowUp), directEmailContext(application.getApplicationChannel(), recruiter));
        when(actionRepository.findAllByApplicationAndActionTypeInAndStatusOrderByRecommendedForAscCreatedAtAsc(
                eq(application),
                anyCollection(),
                eq(ApplicationActionStatus.PENDING)
        )).thenReturn(List.of(existingPendingFollowUp));

        planningService.reconcile(application);

        ApplicationAction savedFollowUp = savedActionOfType(ApplicationActionType.FOLLOW_UP_1);
        assertEquals(existingPendingFollowUp.getUsedMessageTemplateId(), savedFollowUp.getUsedMessageTemplateId());
        assertEquals("Relance courte", savedFollowUp.getMessageSubjectSnapshot());
        assertEquals("Bonjour, je me permets de revenir vers vous.", savedFollowUp.getMessageBodySnapshot());
    }

    private void mockTimeline(
            Application application,
            List<ApplicationAction> timeline,
            FollowUpFeasibilityContext context
    ) {
        when(applicationRepository.findByIdForUpdate(application.getId())).thenReturn(Optional.of(application));
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application)).thenReturn(timeline);
        when(followUpFeasibilityService.resolve(application)).thenReturn(context);
    }

    private ApplicationAction savedActionOfType(ApplicationActionType actionType) {
        return savedActions().stream()
                .filter(action -> action.getActionType() == actionType)
                .findFirst()
                .orElseThrow();
    }

    private List<ApplicationAction> savedActions() {
        ArgumentCaptor<ApplicationAction> captor = ArgumentCaptor.forClass(ApplicationAction.class);
        verify(actionRepository, org.mockito.Mockito.atLeastOnce()).saveAndFlush(captor.capture());
        return captor.getAllValues();
    }

    private Application baseApplication(ApplicationChannel channel) {
        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setApplicationDate(LocalDate.of(2026, 8, 6));
        application.setEffectiveApplicationDate(LocalDate.of(2026, 8, 6));
        application.setApplicationChannel(channel);
        application.setCompanyType(ApplicationCompanyType.STARTUP.name());
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setDoNotFollowUp(false);
        application.setEmployerSaysNoFollowUp(false);
        application.setRollingRecruitment(false);
        application.setUrgentRecruitment(false);
        application.setExplicitContactInvitation(false);
        return application;
    }

    private ApplicationContact emailContact() {
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setEmail("maya@example.com");
        contact.setCreatedAt(Instant.parse("2026-08-07T09:00:00Z"));
        return contact;
    }

    private ApplicationContact linkedinContact(ApplicationContactConnectionStatus connectionStatus) {
        ApplicationContact contact = new ApplicationContact();
        contact.setContactType(ApplicationContactType.RECRUITER);
        contact.setLinkedinUrl("https://linkedin.com/in/maya");
        contact.setConnectionStatus(connectionStatus);
        contact.setCreatedAt(Instant.parse("2026-08-07T09:00:00Z"));
        if (connectionStatus == ApplicationContactConnectionStatus.REQUEST_PENDING) {
            contact.setConnectionRequestedAt(Instant.parse("2026-08-07T10:00:00Z"));
        }
        return contact;
    }

    private FollowUpFeasibilityContext directEmailContext(
            ApplicationChannel applicationChannel,
            ApplicationContact recruiter
    ) {
        return new FollowUpFeasibilityContext(
                applicationChannel,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                true,
                true,
                true,
                false,
                true,
                false,
                false,
                false,
                recruiter,
                recruiter,
                null,
                List.of(recruiter)
        );
    }

    @SuppressWarnings("unchecked")
    private <T> T anyCollection() {
        return (T) any(Collection.class);
    }
}

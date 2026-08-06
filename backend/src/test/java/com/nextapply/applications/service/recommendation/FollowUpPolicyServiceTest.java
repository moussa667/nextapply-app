package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FollowUpPolicyServiceTest {

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private WorkingDayService workingDayService;

    @Mock
    private FollowUpFeasibilityService followUpFeasibilityService;

    @InjectMocks
    private FollowUpPolicyService followUpPolicyService;

    @Test
    void startupSchedulesFollowUp1AfterFourWorkingDays() {
        Application application = buildApplication("STARTUP", ApplicationStatus.APPLIED, false, false);
        LocalDate expectedDate = LocalDate.of(2026, 5, 27);

        when(followUpFeasibilityService.resolve(application)).thenReturn(directFollowUpContext());
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of());
        when(workingDayService.addWorkingDays(application.getEffectiveApplicationDate(), 4))
                .thenReturn(expectedDate);

        ActionRecommendationCandidate candidate = followUpPolicyService.findNextFormalFollowUp(application).orElseThrow();

        assertEquals(ApplicationActionType.FOLLOW_UP_1, candidate.actionType());
        assertEquals(expectedDate, candidate.recommendedFor());
        assertEquals(ApplicationActionChannel.EMAIL, candidate.channel());
    }

    @Test
    void esnSchedulesFollowUp1AfterFiveWorkingDays() {
        Application application = buildApplication("ESN", ApplicationStatus.APPLIED, false, false);
        LocalDate expectedDate = LocalDate.of(2026, 5, 28);

        when(followUpFeasibilityService.resolve(application)).thenReturn(directFollowUpContext());
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of());
        when(workingDayService.addWorkingDays(application.getEffectiveApplicationDate(), 5))
                .thenReturn(expectedDate);

        ActionRecommendationCandidate candidate = followUpPolicyService.findNextFormalFollowUp(application).orElseThrow();

        assertEquals(ApplicationActionType.FOLLOW_UP_1, candidate.actionType());
        assertEquals(expectedDate, candidate.recommendedFor());
    }

    @Test
    void followUp2IsSuggestedOnlyAfterCompletedFollowUp1() {
        Application application = buildApplication("BANK", ApplicationStatus.APPLIED, false, false);

        ApplicationAction doneFollowUp1 = new ApplicationAction();
        doneFollowUp1.setActionType(ApplicationActionType.FOLLOW_UP_1);
        doneFollowUp1.setStatus(ApplicationActionStatus.DONE);
        doneFollowUp1.setCompletedAt(Instant.parse("2026-05-21T10:00:00Z"));
        doneFollowUp1.setRecommendedFor(LocalDate.of(2026, 5, 20));

        when(followUpFeasibilityService.resolve(application)).thenReturn(directFollowUpContext());
        when(actionRepository.findAllByApplicationOrderByRecommendedForAscCreatedAtAsc(application))
                .thenReturn(List.of(doneFollowUp1));
        when(workingDayService.addWorkingDays(LocalDate.of(2026, 5, 21), 5))
                .thenReturn(LocalDate.of(2026, 5, 28));

        ActionRecommendationCandidate candidate = followUpPolicyService.findNextFormalFollowUp(application).orElseThrow();

        assertEquals(ApplicationActionType.FOLLOW_UP_2, candidate.actionType());
        assertEquals(LocalDate.of(2026, 5, 28), candidate.recommendedFor());
    }

    @Test
    void blockingReasonRejectsInterviewAndDoNotFollowUpCases() {
        Application interviewApplication = buildApplication("OTHER", ApplicationStatus.INTERVIEW, false, false);
        Application blockedApplication = buildApplication("OTHER", ApplicationStatus.APPLIED, true, false);

        assertTrue(followUpPolicyService.findBlockingReason(interviewApplication).isPresent());
        assertTrue(followUpPolicyService.findBlockingReason(blockedApplication).isPresent());
    }

    @Test
    void portalApplicationWithoutDirectChannelDoesNotSuggestFormalFollowUp() {
        Application application = buildApplication("ESN", ApplicationStatus.APPLIED, false, false);

        when(followUpFeasibilityService.resolve(application)).thenReturn(new FollowUpFeasibilityContext(
                ApplicationChannel.COMPANY_WEBSITE,
                FollowUpFeasibility.PORTAL_ONLY,
                false,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                List.of()
        ));

        Optional<ActionRecommendationCandidate> candidate = followUpPolicyService.findNextFormalFollowUp(application);

        assertTrue(candidate.isEmpty());
    }

    private Application buildApplication(
            String companyType,
            ApplicationStatus status,
            boolean doNotFollowUp,
            boolean archived
    ) {
        Application application = new Application();
        application.setCompanyType(companyType);
        application.setCurrentStatus(status);
        application.setDoNotFollowUp(doNotFollowUp);
        application.setArchived(archived);
        application.setEffectiveApplicationDate(LocalDate.of(2026, 5, 21));
        application.setApplicationDate(LocalDate.of(2026, 5, 21));
        return application;
    }

    private FollowUpFeasibilityContext directFollowUpContext() {
        return new FollowUpFeasibilityContext(
                ApplicationChannel.DIRECT_EMAIL,
                FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE,
                false,
                true,
                true,
                false,
                false,
                false,
                null,
                null,
                List.of()
        );
    }
}

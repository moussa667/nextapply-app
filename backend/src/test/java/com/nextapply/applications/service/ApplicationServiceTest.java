package com.nextapply.applications.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nextapply.applications.dto.ApplicationDetailResponse;
import com.nextapply.applications.dto.CreateApplicationRequest;
import com.nextapply.applications.dto.ChangeApplicationStatusRequest;
import com.nextapply.applications.dto.UpdateApplicationRequest;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.recommendation.EffectiveApplicationDateService;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    private static final LocalDate APPLICATION_DATE = LocalDate.of(2026, 5, 21);
    private static final LocalDate EFFECTIVE_DATE = LocalDate.of(2026, 5, 22);

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private ActionSyncService actionSyncService;

    @Mock
    private ApplicationArchiveStateService applicationArchiveStateService;

    @Mock
    private EffectiveApplicationDateService effectiveApplicationDateService;

    @Mock
    private ApplicationActionPlanningService planningService;

    @Mock
    private ApplicationActionRepository applicationActionRepository;

    @Mock
    private CandidateCvRepository candidateCvRepository;

    @Mock
    private ApplicationSkillAnalysisService applicationSkillAnalysisService;

    @InjectMocks
    private ApplicationService applicationService;

    @Test
    void createComputesEffectiveDateFromBackendRuleAndDefaultsMissingTime() {
        User user = new User();
        user.setId(UUID.randomUUID());

        CreateApplicationRequest request = new CreateApplicationRequest(
                "Capgemini",
                "Backend Engineer",
                APPLICATION_DATE,
                null,
                "LinkedIn",
                null,
                "Casablanca",
                ApplicationCompanyType.ESN,
                "https://example.com/jobs/backend",
                "Candidate created from MVP form.",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                false,
                null,
                false
        );

        when(effectiveApplicationDateService.calculateEffectiveDate(APPLICATION_DATE, LocalTime.NOON))
                .thenReturn(EFFECTIVE_DATE);
        when(applicationRepository.saveAndFlush(any(Application.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        applicationService.create(user, request);

        verify(applicationRepository).saveAndFlush(any(Application.class));
        verify(effectiveApplicationDateService).calculateEffectiveDate(APPLICATION_DATE, LocalTime.NOON);
        verify(statusHistoryRepository).save(any());
        verify(applicationSkillAnalysisService).syncForApplication(any(Application.class), any(User.class), any());
        verify(actionSyncService).syncApplication(any(Application.class));
    }

    @Test
    void updateRecomputesEffectiveDateUsingSubmittedTime() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setApplicationTime(LocalTime.of(10, 0));

        UpdateApplicationRequest request = new UpdateApplicationRequest(
                "Capgemini",
                "Platform Engineer",
                APPLICATION_DATE,
                LocalTime.of(18, 5),
                "LinkedIn",
                ApplicationChannel.LINKEDIN_EASY_APPLY,
                "Rabat",
                ApplicationCompanyType.ESN,
                "https://example.com/jobs/platform",
                "Updated application time.",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                true,
                false
        );

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(java.util.Optional.of(application));
        when(applicationRepository.saveAndFlush(application)).thenReturn(application);
        when(effectiveApplicationDateService.calculateEffectiveDate(APPLICATION_DATE, LocalTime.of(18, 5)))
                .thenReturn(EFFECTIVE_DATE);

        applicationService.update(user, application.getId(), request);

        assertEquals(LocalTime.of(18, 5), application.getApplicationTime());
        assertEquals(EFFECTIVE_DATE, application.getEffectiveApplicationDate());
        assertEquals(ApplicationChannel.LINKEDIN_EASY_APPLY, application.getApplicationChannel());
        assertEquals(true, application.isHasDirectContact());
        verify(effectiveApplicationDateService).calculateEffectiveDate(APPLICATION_DATE, LocalTime.of(18, 5));
        verify(applicationSkillAnalysisService).syncForApplication(application, user, request.relevantSkills());
        verify(actionSyncService).syncApplication(application);
    }

    @Test
    void listDoesNotCrashWhenOptionalFiltersAreMissing() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCompanyName("Acme");
        application.setJobTitle("Backend Engineer");
        application.setApplicationDate(LocalDate.of(2026, 5, 20));
        application.setApplicationTime(java.time.LocalTime.of(11, 0));
        application.setEffectiveApplicationDate(LocalDate.of(2026, 5, 20));
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setArchived(false);
        application.setDoNotFollowUp(false);
        application.setCreatedAt(Instant.now());
        application.setUpdatedAt(Instant.now());

        when(applicationRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(application));
        when(planningService.findBlockingReasonKey(application)).thenReturn(Optional.empty());
        when(applicationActionRepository.findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                application,
                ApplicationActionStatus.PENDING
        )).thenReturn(List.of());

        List<ApplicationSummaryResponse> responses = applicationService.list(
                user,
                false,
                null,
                null,
                null,
                null
        );

        assertEquals(1, responses.size());
        assertEquals("Acme", responses.getFirst().companyName());
        assertEquals("UNSCHEDULED", responses.getFirst().followUpState().name());
        verify(applicationRepository).findAll(any(Specification.class), any(Sort.class));
        verify(actionSyncService, times(0)).syncApplication(any(Application.class));
    }

    @Test
    void listIncludesNextFormalFollowUpWhenThePolicyCanComputeOne() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCompanyName("Workwide");
        application.setJobTitle("Backend Engineer");
        application.setApplicationDate(LocalDate.of(2026, 7, 21));
        application.setApplicationTime(LocalTime.of(10, 0));
        application.setEffectiveApplicationDate(LocalDate.of(2026, 7, 21));
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setArchived(false);
        application.setDoNotFollowUp(false);
        application.setCreatedAt(Instant.now());
        application.setUpdatedAt(Instant.now());

        ApplicationAction candidate = new ApplicationAction();
        candidate.setId(UUID.randomUUID());
        candidate.setApplication(application);
        candidate.setActionType(ApplicationActionType.FOLLOW_UP_1);
        candidate.setStatus(ApplicationActionStatus.PENDING);
        candidate.setRecommendedFor(LocalDate.of(2026, 7, 28));
        candidate.setTargetDate(LocalDate.of(2026, 7, 28));
        candidate.setChannel(ApplicationActionChannel.EMAIL);
        candidate.setReasoningSummary("Formal follow-up scheduled.");

        when(applicationRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(application));
        when(planningService.findBlockingReasonKey(application)).thenReturn(Optional.empty());
        when(applicationActionRepository.findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                application,
                ApplicationActionStatus.PENDING
        )).thenReturn(List.of(candidate));

        List<ApplicationSummaryResponse> responses = applicationService.list(
                user,
                false,
                null,
                null,
                null,
                null
        );

        assertEquals(1, responses.size());
        assertEquals("SCHEDULED", responses.getFirst().followUpState().name());
        assertEquals(LocalDate.of(2026, 7, 28), responses.getFirst().nextFollowUpDate());
        assertEquals(ApplicationActionType.FOLLOW_UP_1, responses.getFirst().nextFollowUpActionType());
    }

    @Test
    void createArchivesRejectedApplicationImmediately() {
        User user = new User();
        user.setId(UUID.randomUUID());

        CreateApplicationRequest request = new CreateApplicationRequest(
                "Capgemini",
                "Backend Engineer",
                APPLICATION_DATE,
                LocalTime.of(9, 0),
                "LinkedIn",
                ApplicationChannel.LINKEDIN_EASY_APPLY,
                "Casablanca",
                ApplicationCompanyType.ESN,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                false,
                ApplicationStatus.REJECTED,
                false
        );

        when(applicationArchiveStateService.shouldAutoArchive(ApplicationStatus.REJECTED)).thenReturn(true);
        when(effectiveApplicationDateService.calculateEffectiveDate(APPLICATION_DATE, LocalTime.of(9, 0)))
                .thenReturn(EFFECTIVE_DATE);
        when(applicationRepository.saveAndFlush(any(Application.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationDetailResponse response = applicationService.create(user, request);

        assertEquals(ApplicationStatus.REJECTED, response.currentStatus());
        assertEquals(true, response.archived());
    }

    @Test
    void changeStatusToRejectedArchivesApplication() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCurrentStatus(ApplicationStatus.APPLIED);
        application.setArchived(false);

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(java.util.Optional.of(application));
        when(applicationArchiveStateService.shouldAutoArchive(ApplicationStatus.REJECTED)).thenReturn(true);
        when(applicationRepository.saveAndFlush(application)).thenReturn(application);

        ApplicationDetailResponse response = applicationService.changeStatus(
                user,
                application.getId(),
                new ChangeApplicationStatusRequest(ApplicationStatus.REJECTED, "Polite rejection received.")
        );

        assertEquals(ApplicationStatus.REJECTED, response.currentStatus());
        assertEquals(true, response.archived());
        verify(statusHistoryRepository).save(any());
        verify(actionSyncService).syncApplication(application);
    }

    @Test
    void unarchiveRejectsClosedApplication() {
        User user = new User();
        user.setId(UUID.randomUUID());

        Application application = new Application();
        application.setId(UUID.randomUUID());
        application.setUser(user);
        application.setCurrentStatus(ApplicationStatus.REJECTED);
        application.setArchived(true);

        when(applicationRepository.findByIdAndUser(application.getId(), user)).thenReturn(java.util.Optional.of(application));
        when(applicationArchiveStateService.shouldAutoArchive(ApplicationStatus.REJECTED)).thenReturn(true);

        assertThrows(ResponseStatusException.class, () -> applicationService.unarchive(user, application.getId()));
    }

    @Test
    void createRejectsMoreThanFourRelevantSkills() {
        User user = new User();
        user.setId(UUID.randomUUID());

        CreateApplicationRequest request = new CreateApplicationRequest(
                "Capgemini",
                "Backend Engineer",
                APPLICATION_DATE,
                LocalTime.of(9, 0),
                "LinkedIn",
                ApplicationChannel.LINKEDIN_EASY_APPLY,
                "Casablanca",
                ApplicationCompanyType.ESN,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(".NET", "ASP.NET Core", "PostgreSQL", "Spring Boot", "Docker"),
                null,
                false,
                false,
                false,
                ApplicationStatus.APPLIED,
                false
        );

        when(effectiveApplicationDateService.calculateEffectiveDate(APPLICATION_DATE, LocalTime.of(9, 0)))
                .thenReturn(EFFECTIVE_DATE);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.create(user, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Select up to 4 relevant skills", exception.getReason());
    }
}

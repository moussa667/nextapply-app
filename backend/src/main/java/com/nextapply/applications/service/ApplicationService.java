package com.nextapply.applications.service;

import com.nextapply.applications.dto.ApplicationDetailResponse;
import com.nextapply.applications.dto.ApplicationStatusHistoryResponse;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.dto.ChangeApplicationStatusRequest;
import com.nextapply.applications.dto.CreateApplicationRequest;
import com.nextapply.applications.dto.UpdateApplicationRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationStatusHistory;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private static final ApplicationStatus DEFAULT_INITIAL_STATUS = ApplicationStatus.APPLIED;

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final ActionSyncService actionSyncService;

    @Transactional
    public ApplicationDetailResponse create(User currentUser, CreateApplicationRequest request) {
        ApplicationStatus initialStatus = request.currentStatus() == null
                ? DEFAULT_INITIAL_STATUS
                : request.currentStatus();

        Application application = new Application();
        application.setUser(currentUser);
        application.setCurrentStatus(initialStatus);
        applyCreateFields(application, request);

        Application savedApplication = applicationRepository.saveAndFlush(application);
        createStatusHistory(savedApplication, null, initialStatus, currentUser, null);
        actionSyncService.syncApplication(savedApplication);

        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional(readOnly = true)
    public List<ApplicationSummaryResponse> list(User currentUser, boolean archived) {
        return applicationRepository.findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(
                        currentUser,
                        archived
                )
                .stream()
                .map(ApplicationSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationDetailResponse getDetail(User currentUser, UUID applicationId) {
        return ApplicationDetailResponse.from(findOwnedApplication(applicationId, currentUser));
    }

    @Transactional
    public ApplicationDetailResponse update(User currentUser, UUID applicationId, UpdateApplicationRequest request) {
        Application application = findOwnedApplication(applicationId, currentUser);
        applyUpdateFields(application, request);

        Application savedApplication = applicationRepository.saveAndFlush(application);
        actionSyncService.syncApplication(savedApplication);
        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional
    public ApplicationDetailResponse archive(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        application.setArchived(true);

        Application savedApplication = applicationRepository.saveAndFlush(application);
        actionSyncService.syncApplication(savedApplication);
        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional
    public ApplicationDetailResponse unarchive(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        application.setArchived(false);

        Application savedApplication = applicationRepository.saveAndFlush(application);
        actionSyncService.syncApplication(savedApplication);
        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional
    public ApplicationDetailResponse changeStatus(
            User currentUser,
            UUID applicationId,
            ChangeApplicationStatusRequest request
    ) {
        Application application = findOwnedApplication(applicationId, currentUser);
        ApplicationStatus previousStatus = application.getCurrentStatus();

        if (previousStatus == request.status()) {
            return ApplicationDetailResponse.from(application);
        }

        application.setCurrentStatus(request.status());
        Application savedApplication = applicationRepository.saveAndFlush(application);
        createStatusHistory(
                savedApplication,
                previousStatus,
                request.status(),
                currentUser,
                trimToNull(request.note())
        );
        actionSyncService.syncApplication(savedApplication);

        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional(readOnly = true)
    public List<ApplicationStatusHistoryResponse> listStatusHistory(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        return statusHistoryRepository.findAllByApplicationOrderByChangedAtDesc(application)
                .stream()
                .map(ApplicationStatusHistoryResponse::from)
                .toList();
    }

    private Application findOwnedApplication(UUID applicationId, User currentUser) {
        return applicationRepository.findByIdAndUser(applicationId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    }

    private void applyCreateFields(Application application, CreateApplicationRequest request) {
        application.setCompanyName(request.companyName().trim());
        application.setJobTitle(request.jobTitle().trim());
        application.setApplicationDate(request.applicationDate());
        application.setEffectiveApplicationDate(resolveEffectiveApplicationDate(
                request.applicationDate(),
                request.effectiveApplicationDate()
        ));
        application.setChannel(trimToNull(request.channel()));
        application.setLocation(trimToNull(request.location()));
        application.setCompanyType(trimToNull(request.companyType()));
        application.setJobUrl(trimToNull(request.jobUrl()));
        application.setNotes(trimToNull(request.notes()));
        application.setDoNotFollowUp(request.doNotFollowUp());
        application.setArchived(false);
    }

    private void applyUpdateFields(Application application, UpdateApplicationRequest request) {
        application.setCompanyName(request.companyName().trim());
        application.setJobTitle(request.jobTitle().trim());
        application.setApplicationDate(request.applicationDate());
        application.setEffectiveApplicationDate(resolveEffectiveApplicationDate(
                request.applicationDate(),
                request.effectiveApplicationDate()
        ));
        application.setChannel(trimToNull(request.channel()));
        application.setLocation(trimToNull(request.location()));
        application.setCompanyType(trimToNull(request.companyType()));
        application.setJobUrl(trimToNull(request.jobUrl()));
        application.setNotes(trimToNull(request.notes()));
        application.setDoNotFollowUp(request.doNotFollowUp());
    }

    private LocalDate resolveEffectiveApplicationDate(LocalDate applicationDate, LocalDate effectiveApplicationDate) {
        return effectiveApplicationDate == null ? applicationDate : effectiveApplicationDate;
    }

    private void createStatusHistory(
            Application application,
            ApplicationStatus previousStatus,
            ApplicationStatus newStatus,
            User changedBy,
            String note
    ) {
        ApplicationStatusHistory statusHistory = new ApplicationStatusHistory();
        statusHistory.setApplication(application);
        statusHistory.setPreviousStatus(previousStatus);
        statusHistory.setNewStatus(newStatus);
        statusHistory.setChangedAt(Instant.now());
        statusHistory.setChangedByUser(changedBy);
        statusHistory.setNote(note);

        statusHistoryRepository.save(statusHistory);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }
}

package com.nextapply.applications.service;

import com.nextapply.applications.dto.ApplicationDetailResponse;
import com.nextapply.applications.dto.ApplicationStatusHistoryResponse;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.dto.ChangeApplicationStatusRequest;
import com.nextapply.applications.dto.CreateApplicationRequest;
import com.nextapply.applications.dto.UpdateApplicationRequest;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.entity.ApplicationStatusHistory;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.ApplicationListFollowUpState;
import com.nextapply.applications.enums.ApplicationCompanyType;
import com.nextapply.applications.enums.ApplicationListSort;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.profile.entity.CandidateCv;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.repository.ApplicationStatusHistoryRepository;
import com.nextapply.applications.service.action.ApplicationActionPlanningService;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.recommendation.EffectiveApplicationDateService;
import com.nextapply.applications.service.recommendation.ActionRecommendationCandidate;
import com.nextapply.shared.text.SkillTextSupport;
import com.nextapply.users.entity.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class ApplicationService {

    private static final ApplicationStatus DEFAULT_INITIAL_STATUS = ApplicationStatus.APPLIED;
    private static final LocalTime DEFAULT_APPLICATION_TIME = LocalTime.NOON;

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository statusHistoryRepository;
    private final ActionSyncService actionSyncService;
    private final ApplicationArchiveStateService applicationArchiveStateService;
    private final EffectiveApplicationDateService effectiveApplicationDateService;
    private final ApplicationActionPlanningService planningService;
    private final ApplicationActionRepository applicationActionRepository;
    private final CandidateCvRepository candidateCvRepository;
    private final ApplicationSkillAnalysisService applicationSkillAnalysisService;

    @Transactional
    public ApplicationDetailResponse create(User currentUser, CreateApplicationRequest request) {
        ApplicationStatus initialStatus = request.currentStatus() == null
                ? DEFAULT_INITIAL_STATUS
                : request.currentStatus();

        Application application = new Application();
        application.setUser(currentUser);
        application.setCurrentStatus(initialStatus);
        applyCreateFields(application, currentUser, request);
        application.setArchived(applicationArchiveStateService.shouldAutoArchive(initialStatus));

        Application savedApplication = applicationRepository.saveAndFlush(application);
        applicationSkillAnalysisService.syncForApplication(savedApplication, currentUser, request.relevantSkills());
        createStatusHistory(savedApplication, null, initialStatus, currentUser, null);
        actionSyncService.syncApplication(savedApplication);

        return ApplicationDetailResponse.from(savedApplication);
    }

    @Transactional
    public List<ApplicationSummaryResponse> list(
            User currentUser,
            boolean archived,
            String query,
            ApplicationStatus status,
            Boolean doNotFollowUp,
            ApplicationListSort sort
    ) {
        applicationArchiveStateService.normalizeAutoArchivedApplications(currentUser);

        Specification<Application> specification = Specification.where(hasUser(currentUser))
                .and(hasArchived(archived));
        specification = andIfPresent(specification, hasQuery(query));
        specification = andIfPresent(specification, hasStatus(status));
        specification = andIfPresent(specification, hasDoNotFollowUp(doNotFollowUp));

        return applicationRepository.findAll(specification, resolveSort(sort))
                .stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    @Transactional
    public ApplicationDetailResponse getDetail(User currentUser, UUID applicationId) {
        Application application = findOwnedApplication(applicationId, currentUser);
        return ApplicationDetailResponse.from(applicationArchiveStateService.normalizeArchiveState(application));
    }

    @Transactional
    public ApplicationDetailResponse update(User currentUser, UUID applicationId, UpdateApplicationRequest request) {
        Application application = findOwnedApplication(applicationId, currentUser);
        applyUpdateFields(application, currentUser, request);
        if (applicationArchiveStateService.shouldAutoArchive(application.getCurrentStatus())) {
            application.setArchived(true);
        }

        Application savedApplication = applicationRepository.saveAndFlush(application);
        applicationSkillAnalysisService.syncForApplication(savedApplication, currentUser, request.relevantSkills());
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
        if (applicationArchiveStateService.shouldAutoArchive(application.getCurrentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Closed applications must remain archived until their status changes."
            );
        }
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
            return ApplicationDetailResponse.from(applicationArchiveStateService.normalizeArchiveState(application));
        }

        application.setCurrentStatus(request.status());
        if (applicationArchiveStateService.shouldAutoArchive(request.status())) {
            application.setArchived(true);
        }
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

    private void applyCreateFields(Application application, User currentUser, CreateApplicationRequest request) {
        LocalTime applicationTime = resolveApplicationTime(request.applicationTime(), null);
        ApplicationChannel applicationChannel = resolveApplicationChannel(
                request.applicationChannel(),
                request.channel()
        );
        boolean recruiterEmailKnown = Boolean.TRUE.equals(request.recruiterEmailKnown());
        boolean recruiterLinkedinKnown = Boolean.TRUE.equals(request.recruiterLinkedinKnown());
        boolean hasDirectContact = Boolean.TRUE.equals(request.hasDirectContact())
                || recruiterEmailKnown
                || recruiterLinkedinKnown;
        application.setCompanyName(request.companyName().trim());
        application.setJobTitle(normalizePlainText(request.jobTitle()));
        application.setApplicationDate(request.applicationDate());
        application.setApplicationTime(applicationTime);
        application.setEffectiveApplicationDate(resolveEffectiveApplicationDate(request.applicationDate(), applicationTime));
        application.setApplicationChannel(applicationChannel);
        application.setChannel(resolveStoredChannelLabel(request.channel(), applicationChannel));
        application.setLocation(trimToNull(request.location()));
        application.setCompanyType(toStoredCompanyType(request.companyType()));
        application.setJobUrl(trimToNull(request.jobUrl()));
        application.setNotes(normalizePlainText(request.notes()));
        application.setJobDescription(normalizePlainText(request.jobDescription()));
        application.setProcessSpeed(request.processSpeed());
        application.setApplicationClosingDate(request.applicationClosingDate());
        application.setEmployerExpectedResponseDate(request.employerExpectedResponseDate());
        application.setResponseReceivedAt(request.responseReceivedAt());
        application.setNextExpectedContactDate(request.nextExpectedContactDate());
        application.setEmployerResponseDelayDays(request.employerResponseDelayDays());
        application.setDoNotContactBefore(request.doNotContactBefore());
        application.setEmployerSaysNoFollowUp(Boolean.TRUE.equals(request.employerSaysNoFollowUp()));
        application.setRollingRecruitment(Boolean.TRUE.equals(request.rollingRecruitment()));
        application.setUrgentRecruitment(Boolean.TRUE.equals(request.urgentRecruitment()));
        application.setExplicitContactInvitation(Boolean.TRUE.equals(request.explicitContactInvitation()));
        application.setExplicitInstructionNotes(normalizePlainText(request.explicitInstructionNotes()));
        application.setSelectedCv(resolveSelectedCv(currentUser, request.selectedCvId()));
        application.setRequiredSkills(normalizeSkillList(request.requiredSkills(), 20, "Too many required skills provided"));
        application.setRelevantSkills(normalizeSkillList(request.relevantSkills(), 4, "Select up to 4 relevant skills"));
        application.setFitStatement(normalizePlainText(request.fitStatement()));
        application.setHasDirectContact(hasDirectContact);
        application.setRecruiterEmailKnown(recruiterEmailKnown);
        application.setRecruiterLinkedinKnown(recruiterLinkedinKnown);
        application.setDoNotFollowUp(request.doNotFollowUp());
        application.setArchived(false);
    }

    private void applyUpdateFields(Application application, User currentUser, UpdateApplicationRequest request) {
        LocalTime applicationTime = resolveApplicationTime(request.applicationTime(), application.getApplicationTime());
        ApplicationChannel applicationChannel = resolveApplicationChannel(
                request.applicationChannel(),
                request.channel()
        );
        boolean recruiterEmailKnown = Boolean.TRUE.equals(request.recruiterEmailKnown());
        boolean recruiterLinkedinKnown = Boolean.TRUE.equals(request.recruiterLinkedinKnown());
        boolean hasDirectContact = Boolean.TRUE.equals(request.hasDirectContact())
                || recruiterEmailKnown
                || recruiterLinkedinKnown;
        application.setCompanyName(request.companyName().trim());
        application.setJobTitle(normalizePlainText(request.jobTitle()));
        application.setApplicationDate(request.applicationDate());
        application.setApplicationTime(applicationTime);
        application.setEffectiveApplicationDate(resolveEffectiveApplicationDate(request.applicationDate(), applicationTime));
        application.setApplicationChannel(applicationChannel);
        application.setChannel(resolveStoredChannelLabel(request.channel(), applicationChannel));
        application.setLocation(trimToNull(request.location()));
        application.setCompanyType(toStoredCompanyType(request.companyType()));
        application.setJobUrl(trimToNull(request.jobUrl()));
        application.setNotes(normalizePlainText(request.notes()));
        application.setJobDescription(normalizePlainText(request.jobDescription()));
        application.setProcessSpeed(request.processSpeed());
        application.setApplicationClosingDate(request.applicationClosingDate());
        application.setEmployerExpectedResponseDate(request.employerExpectedResponseDate());
        application.setResponseReceivedAt(request.responseReceivedAt());
        application.setNextExpectedContactDate(request.nextExpectedContactDate());
        application.setEmployerResponseDelayDays(request.employerResponseDelayDays());
        application.setDoNotContactBefore(request.doNotContactBefore());
        application.setEmployerSaysNoFollowUp(Boolean.TRUE.equals(request.employerSaysNoFollowUp()));
        application.setRollingRecruitment(Boolean.TRUE.equals(request.rollingRecruitment()));
        application.setUrgentRecruitment(Boolean.TRUE.equals(request.urgentRecruitment()));
        application.setExplicitContactInvitation(Boolean.TRUE.equals(request.explicitContactInvitation()));
        application.setExplicitInstructionNotes(normalizePlainText(request.explicitInstructionNotes()));
        application.setSelectedCv(resolveSelectedCv(currentUser, request.selectedCvId()));
        application.setRequiredSkills(normalizeSkillList(request.requiredSkills(), 20, "Too many required skills provided"));
        application.setRelevantSkills(normalizeSkillList(request.relevantSkills(), 4, "Select up to 4 relevant skills"));
        application.setFitStatement(normalizePlainText(request.fitStatement()));
        application.setHasDirectContact(hasDirectContact);
        application.setRecruiterEmailKnown(recruiterEmailKnown);
        application.setRecruiterLinkedinKnown(recruiterLinkedinKnown);
        application.setDoNotFollowUp(request.doNotFollowUp());
    }

    private LocalDate resolveEffectiveApplicationDate(LocalDate applicationDate, LocalTime applicationTime) {
        return effectiveApplicationDateService.calculateEffectiveDate(applicationDate, applicationTime);
    }

    private LocalTime resolveApplicationTime(LocalTime requestedTime, LocalTime existingTime) {
        if (requestedTime != null) {
            return requestedTime.withSecond(0).withNano(0);
        }

        if (existingTime != null) {
            return existingTime.withSecond(0).withNano(0);
        }

        return DEFAULT_APPLICATION_TIME;
    }

    private String toStoredCompanyType(ApplicationCompanyType companyType) {
        return companyType == null ? null : companyType.name();
    }

    private ApplicationChannel resolveApplicationChannel(ApplicationChannel applicationChannel, String legacyChannel) {
        if (applicationChannel != null) {
            return applicationChannel;
        }

        return ApplicationChannel.fromLegacyValue(legacyChannel);
    }

    private String resolveStoredChannelLabel(String legacyChannel, ApplicationChannel applicationChannel) {
        String trimmedLegacy = trimToNull(legacyChannel);

        if (applicationChannel == null) {
            return trimmedLegacy;
        }

        if (applicationChannel == ApplicationChannel.UNKNOWN) {
            return trimmedLegacy;
        }

        return applicationChannel.label();
    }

    private CandidateCv resolveSelectedCv(User currentUser, UUID selectedCvId) {
        if (selectedCvId == null) {
            return null;
        }

        return candidateCvRepository.findByIdAndUser(selectedCvId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected CV not found"));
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

    private String normalizePlainText(String value) {
        return SkillTextSupport.normalizePlainText(value);
    }

    private List<String> normalizeSkillList(List<String> rawSkills, int maxCount, String message) {
        try {
            return SkillTextSupport.normalizeSkillList(rawSkills, maxCount);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message, exception);
        }
    }

    private ApplicationSummaryResponse toSummaryResponse(Application application) {
        if (planningService.findBlockingReasonKey(application).isPresent()) {
            return ApplicationSummaryResponse.from(application, ApplicationListFollowUpState.BLOCKED, null);
        }

        ActionRecommendationCandidate nextFollowUp = applicationActionRepository
                .findAllByApplicationAndStatusOrderByRecommendedForAscCreatedAtAsc(
                        application,
                        ApplicationActionStatus.PENDING
                )
                .stream()
                .filter(action -> action.getActionType() != ApplicationActionType.NOTE)
                .findFirst()
                .map(action -> new ActionRecommendationCandidate(
                        action.getActionType(),
                        action.getTargetDate() == null ? action.getRecommendedFor() : action.getTargetDate(),
                        action.getChannel(),
                        action.getTargetContact(),
                        action.getReasoningSummary()
                ))
                .orElse(null);

        return ApplicationSummaryResponse.from(
                application,
                nextFollowUp == null
                        ? ApplicationListFollowUpState.UNSCHEDULED
                        : ApplicationListFollowUpState.SCHEDULED,
                nextFollowUp
        );
    }

    private Specification<Application> hasUser(User currentUser) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("user"), currentUser);
    }

    private Specification<Application> hasArchived(boolean archived) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("archived"), archived);
    }

    private Specification<Application> hasQuery(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }

        String[] terms = query.trim().toLowerCase().split("\\s+");
        return (root, criteriaQuery, criteriaBuilder) -> {
            List<jakarta.persistence.criteria.Predicate> perTermPredicates = new ArrayList<>();

            for (String term : terms) {
                String likeTerm = "%" + term + "%";
                perTermPredicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("companyName")), likeTerm),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("jobTitle")), likeTerm),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("channel")), likeTerm),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("location")), likeTerm),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("companyType")), likeTerm),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("notes")), likeTerm)
                ));
            }

            return criteriaBuilder.and(perTermPredicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private Specification<Application> hasStatus(ApplicationStatus status) {
        if (status == null) {
            return null;
        }

        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("currentStatus"), status);
    }

    private Specification<Application> hasDoNotFollowUp(Boolean doNotFollowUp) {
        if (doNotFollowUp == null) {
            return null;
        }

        return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("doNotFollowUp"), doNotFollowUp);
    }

    private Specification<Application> andIfPresent(
            Specification<Application> baseSpecification,
            Specification<Application> otherSpecification
    ) {
        return otherSpecification == null ? baseSpecification : baseSpecification.and(otherSpecification);
    }

    private Sort resolveSort(ApplicationListSort sort) {
        ApplicationListSort resolvedSort = sort == null ? ApplicationListSort.UPDATED_AT_DESC : sort;
        return switch (resolvedSort) {
            case APPLICATION_DATE_DESC -> Sort.by(
                    Sort.Order.desc("applicationDate"),
                    Sort.Order.desc("createdAt")
            );
            case APPLICATION_DATE_ASC -> Sort.by(
                    Sort.Order.asc("applicationDate"),
                    Sort.Order.desc("createdAt")
            );
            case COMPANY_NAME_ASC -> Sort.by(
                    Sort.Order.asc("companyName").ignoreCase(),
                    Sort.Order.desc("updatedAt")
            );
            case COMPANY_NAME_DESC -> Sort.by(
                    Sort.Order.desc("companyName").ignoreCase(),
                    Sort.Order.desc("updatedAt")
            );
            case STATUS_ASC -> Sort.by(
                    Sort.Order.asc("currentStatus"),
                    Sort.Order.asc("companyName").ignoreCase()
            );
            case UPDATED_AT_DESC -> Sort.by(
                    Sort.Order.desc("updatedAt"),
                    Sort.Order.desc("createdAt")
            );
        };
    }
}

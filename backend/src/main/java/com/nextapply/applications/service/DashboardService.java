package com.nextapply.applications.service;

import com.nextapply.applications.dto.ActionSummaryResponse;
import com.nextapply.applications.dto.ApplicationSummaryResponse;
import com.nextapply.applications.dto.DashboardStatusCountResponse;
import com.nextapply.applications.dto.DashboardSummaryResponse;
import com.nextapply.applications.entity.Application;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.enums.ApplicationListFollowUpState;
import com.nextapply.applications.enums.ApplicationStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.applications.service.action.ActionSyncService;
import com.nextapply.applications.service.recommendation.ActionRecommendationCandidate;
import com.nextapply.applications.service.recommendation.FollowUpPolicyService;
import com.nextapply.users.entity.User;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final ActionSyncService actionSyncService;
    private final ApplicationArchiveStateService applicationArchiveStateService;
    private final FollowUpPolicyService followUpPolicyService;

    @Transactional
    public DashboardSummaryResponse getSummary(User currentUser) {
        applicationArchiveStateService.normalizeAutoArchivedApplications(currentUser);
        actionSyncService.syncActiveApplications(currentUser);

        List<Application> activeApplications = applicationRepository
                .findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(currentUser, false);
        List<Application> archivedApplications = applicationRepository
                .findAllByUserAndArchivedOrderByApplicationDateDescCreatedAtDesc(currentUser, true);

        LocalDate today = LocalDate.now();
        List<ActionSummaryResponse> todayActions = actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForOrderByCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();
        List<ActionSummaryResponse> overdueActions = actionRepository
                .findAllByApplication_UserAndApplication_ArchivedFalseAndStatusAndRecommendedForBeforeOrderByRecommendedForAscCreatedAtAsc(
                        currentUser,
                        ApplicationActionStatus.PENDING,
                        today
                )
                .stream()
                .map(action -> ActionSummaryResponse.from(action, today))
                .toList();

        return new DashboardSummaryResponse(
                activeApplications.size(),
                archivedApplications.size(),
                countInterviewPipeline(activeApplications),
                countFollowUpBlocked(activeApplications),
                todayActions.size(),
                overdueActions.size(),
                buildStatusBreakdown(activeApplications),
                buildPriorityActions(today, overdueActions, todayActions),
                buildRecentApplications(activeApplications)
        );
    }

    private int countInterviewPipeline(List<Application> applications) {
        return Math.toIntExact(applications.stream()
                .filter(application -> application.getCurrentStatus() == ApplicationStatus.INTERVIEW
                        || application.getCurrentStatus() == ApplicationStatus.TECHNICAL_TEST)
                .count());
    }

    private int countFollowUpBlocked(List<Application> applications) {
        return Math.toIntExact(applications.stream()
                .filter(Application::isDoNotFollowUp)
                .count());
    }

    private List<DashboardStatusCountResponse> buildStatusBreakdown(List<Application> applications) {
        Map<ApplicationStatus, Long> counts = new EnumMap<>(ApplicationStatus.class);
        applications.forEach(application -> counts.merge(application.getCurrentStatus(), 1L, Long::sum));

        return Stream.of(ApplicationStatus.values())
                .map(status -> new DashboardStatusCountResponse(status, counts.getOrDefault(status, 0L)))
                .filter(item -> item.count() > 0)
                .toList();
    }

    private List<ActionSummaryResponse> buildPriorityActions(
            LocalDate today,
            List<ActionSummaryResponse> overdueActions,
            List<ActionSummaryResponse> todayActions
    ) {
        Comparator<ActionSummaryResponse> comparator = Comparator
                .comparing(ActionSummaryResponse::isOverdue)
                .reversed()
                .thenComparing(action -> action.recommendedFor() == null ? today.plusYears(10) : action.recommendedFor())
                .thenComparing(ActionSummaryResponse::companyName, String.CASE_INSENSITIVE_ORDER);

        return Stream.concat(overdueActions.stream(), todayActions.stream())
                .sorted(comparator)
                .limit(5)
                .toList();
    }

    private List<ApplicationSummaryResponse> buildRecentApplications(List<Application> applications) {
        return applications.stream()
                .sorted(Comparator.comparing(Application::getUpdatedAt).reversed())
                .limit(5)
                .map(this::toSummaryResponse)
                .toList();
    }

    private ApplicationSummaryResponse toSummaryResponse(Application application) {
        if (followUpPolicyService.findBlockingReason(application).isPresent()) {
            return ApplicationSummaryResponse.from(application, ApplicationListFollowUpState.BLOCKED, null);
        }

        ActionRecommendationCandidate nextFollowUp = followUpPolicyService.findNextFormalFollowUp(application)
                .orElse(null);

        return ApplicationSummaryResponse.from(
                application,
                nextFollowUp == null
                        ? ApplicationListFollowUpState.UNSCHEDULED
                        : ApplicationListFollowUpState.SCHEDULED,
                nextFollowUp
        );
    }
}

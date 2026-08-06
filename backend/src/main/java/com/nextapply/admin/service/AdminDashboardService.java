package com.nextapply.admin.service;

import com.nextapply.admin.dto.AdminDailyMetricPointResponse;
import com.nextapply.admin.dto.AdminCvAnalysisInsightsResponse;
import com.nextapply.admin.dto.AdminDashboardActivityResponse;
import com.nextapply.admin.dto.AdminDashboardKpiResponse;
import com.nextapply.admin.dto.AdminDashboardSummaryResponse;
import com.nextapply.admin.dto.AdminRecentEmailLogResponse;
import com.nextapply.admin.dto.AdminRecentUserResponse;
import com.nextapply.admin.repository.AdminEmailLogRepository;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.profile.enums.CvAnalysisStatus;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvAnalysisRunRepository;
import com.nextapply.users.entity.User;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationActionRepository actionRepository;
    private final AdminEmailLogRepository adminEmailLogRepository;
    private final CandidateCvRepository candidateCvRepository;
    private final CvAnalysisRunRepository cvAnalysisRunRepository;

    @Transactional(readOnly = true)
    public AdminDashboardSummaryResponse getSummary() {
        Instant now = Instant.now();
        Instant startOfToday = LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant startOfSevenDays = LocalDate.now(ZoneOffset.UTC).minusDays(6).atStartOfDay().toInstant(ZoneOffset.UTC);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        AdminDashboardKpiResponse kpis = new AdminDashboardKpiResponse(
                userRepository.count(),
                userRepository.countByCreatedAtGreaterThanEqual(startOfToday),
                userRepository.countByCreatedAtGreaterThanEqual(startOfSevenDays),
                userRepository.countByLastSeenAtGreaterThanEqual(startOfToday),
                userRepository.countByLastSeenAtGreaterThanEqual(startOfSevenDays),
                userRepository.countByEmailVerifiedFalse(),
                userRepository.countBySuspendedTrue(),
                applicationRepository.count(),
                actionRepository.count(),
                actionRepository.countByStatusAndRecommendedForAndApplication_ArchivedFalse(
                        ApplicationActionStatus.PENDING,
                        today
                ),
                actionRepository.countByStatusAndRecommendedForBeforeAndApplication_ArchivedFalse(
                        ApplicationActionStatus.PENDING,
                        today
                )
        );
        CvAnalysisRunRepository.CvAnalysisRunMetricsProjection cvMetrics = cvAnalysisRunRepository.summarizeSuccessfulRuns();
        long totalProposedSkills = cvMetrics == null ? 0L : cvMetrics.getTotalProposedSkills();
        long totalConfirmedSkills = cvMetrics == null ? 0L : cvMetrics.getTotalConfirmedSkills();
        long totalRejectedSkills = cvMetrics == null ? 0L : cvMetrics.getTotalRejectedSkills();
        double confirmedSkillRate = totalProposedSkills == 0L
                ? 0.0
                : (double) totalConfirmedSkills / totalProposedSkills;
        double rejectedSkillRate = totalProposedSkills == 0L
                ? 0.0
                : (double) totalRejectedSkills / totalProposedSkills;
        AdminCvAnalysisInsightsResponse cvAnalysis = new AdminCvAnalysisInsightsResponse(
                candidateCvRepository.countByAnalysisStatus(CvAnalysisStatus.ANALYZED),
                cvMetrics == null || cvMetrics.getAverageProposedSkills() == null ? 0.0 : cvMetrics.getAverageProposedSkills(),
                confirmedSkillRate,
                rejectedSkillRate,
                cvMetrics == null ? 0L : cvMetrics.getTotalManualSkills(),
                cvMetrics == null ? 0L : cvMetrics.getZeroSkillAnalyses(),
                cvMetrics == null ? 0L : cvMetrics.getUsersWhoReanalyzed()
        );

        return new AdminDashboardSummaryResponse(
                now,
                kpis,
                cvAnalysis,
                userRepository.findTop5ByOrderByCreatedAtDesc().stream().map(AdminRecentUserResponse::from).toList(),
                userRepository.findTop5ByEmailVerifiedTrueAndEmailVerifiedAtIsNotNullOrderByEmailVerifiedAtDesc()
                        .stream()
                        .map(AdminRecentUserResponse::from)
                        .toList(),
                userRepository.findTop5ByLastSeenAtIsNotNullOrderByLastSeenAtDesc()
                        .stream()
                        .map(AdminRecentUserResponse::from)
                        .toList(),
                adminEmailLogRepository.findTop10ByOrderBySentAtDesc()
                        .stream()
                        .map(AdminRecentEmailLogResponse::from)
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public AdminDashboardActivityResponse getActivity(int requestedDays) {
        int days = Math.min(Math.max(requestedDays, 1), 90);
        LocalDate endDate = LocalDate.now(ZoneOffset.UTC);
        LocalDate startDate = endDate.minusDays(days - 1L);
        Instant startInstant = startDate.atStartOfDay().toInstant(ZoneOffset.UTC);

        Map<LocalDate, Long> registrationsByDay = aggregateUsersByDay(
                userRepository.findAllByOrderByCreatedAtDesc(),
                startDate,
                endDate,
                User::getCreatedAt
        );
        Map<LocalDate, Long> activeUsersByDay = aggregateUsersByDay(
                userRepository.findAllByActiveTrueAndSuspendedFalseOrderByCreatedAtDesc(),
                startDate,
                endDate,
                User::getLastSeenAt
        );

        return new AdminDashboardActivityResponse(
                Instant.now(),
                days,
                toSeries(registrationsByDay, startDate, days),
                toSeries(activeUsersByDay, startDate, days)
        );
    }

    private Map<LocalDate, Long> aggregateUsersByDay(
            List<User> users,
            LocalDate startDate,
            LocalDate endDate,
            java.util.function.Function<User, Instant> instantExtractor
    ) {
        Map<LocalDate, Long> counts = new LinkedHashMap<>();

        for (User user : users) {
            Instant instant = instantExtractor.apply(user);
            if (instant == null) {
                continue;
            }

            LocalDate day = instant.atZone(ZoneOffset.UTC).toLocalDate();
            if (day.isBefore(startDate) || day.isAfter(endDate)) {
                continue;
            }

            counts.merge(day, 1L, Long::sum);
        }

        return counts;
    }

    private List<AdminDailyMetricPointResponse> toSeries(
            Map<LocalDate, Long> counts,
            LocalDate startDate,
            int days
    ) {
        List<AdminDailyMetricPointResponse> series = new ArrayList<>(days);

        for (int index = 0; index < days; index++) {
            LocalDate date = startDate.plusDays(index);
            series.add(new AdminDailyMetricPointResponse(date, counts.getOrDefault(date, 0L)));
        }

        return series;
    }
}

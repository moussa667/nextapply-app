package com.nextapply.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.nextapply.admin.dto.AdminDashboardSummaryResponse;
import com.nextapply.admin.repository.AdminEmailLogRepository;
import com.nextapply.applications.enums.ApplicationActionStatus;
import com.nextapply.applications.repository.ApplicationActionRepository;
import com.nextapply.applications.repository.ApplicationRepository;
import com.nextapply.profile.enums.CvAnalysisStatus;
import com.nextapply.profile.repository.CandidateCvRepository;
import com.nextapply.profile.repository.CvAnalysisRunRepository;
import com.nextapply.users.repository.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationActionRepository actionRepository;

    @Mock
    private AdminEmailLogRepository adminEmailLogRepository;

    @Mock
    private CandidateCvRepository candidateCvRepository;

    @Mock
    private CvAnalysisRunRepository cvAnalysisRunRepository;

    @InjectMocks
    private AdminDashboardService adminDashboardService;

    @Test
    void getSummaryIncludesCvAnalysisInsights() {
        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);

        when(userRepository.count()).thenReturn(14L);
        when(userRepository.countByCreatedAtGreaterThanEqual(org.mockito.ArgumentMatchers.any(Instant.class))).thenReturn(2L, 8L);
        when(userRepository.countByLastSeenAtGreaterThanEqual(org.mockito.ArgumentMatchers.any(Instant.class))).thenReturn(4L, 11L);
        when(userRepository.countByEmailVerifiedFalse()).thenReturn(3L);
        when(userRepository.countBySuspendedTrue()).thenReturn(1L);
        when(applicationRepository.count()).thenReturn(27L);
        when(actionRepository.count()).thenReturn(54L);
        when(actionRepository.countByStatusAndRecommendedForAndApplication_ArchivedFalse(ApplicationActionStatus.PENDING, today))
                .thenReturn(6L);
        when(actionRepository.countByStatusAndRecommendedForBeforeAndApplication_ArchivedFalse(ApplicationActionStatus.PENDING, today))
                .thenReturn(5L);
        when(candidateCvRepository.countByAnalysisStatus(CvAnalysisStatus.ANALYZED)).thenReturn(9L);
        when(cvAnalysisRunRepository.summarizeSuccessfulRuns()).thenReturn(new MetricsProjectionStub(
                12L,
                48L,
                30L,
                6L,
                10L,
                2L,
                4L,
                4.0
        ));
        when(userRepository.findTop5ByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(userRepository.findTop5ByEmailVerifiedTrueAndEmailVerifiedAtIsNotNullOrderByEmailVerifiedAtDesc()).thenReturn(List.of());
        when(userRepository.findTop5ByLastSeenAtIsNotNullOrderByLastSeenAtDesc()).thenReturn(List.of());
        when(adminEmailLogRepository.findTop10ByOrderBySentAtDesc()).thenReturn(List.of());

        AdminDashboardSummaryResponse response = adminDashboardService.getSummary();

        assertEquals(9L, response.cvAnalysis().analyzedCvCount());
        assertEquals(4.0, response.cvAnalysis().averageSuggestedSkills());
        assertEquals(0.625, response.cvAnalysis().confirmedSkillRate());
        assertEquals(0.125, response.cvAnalysis().rejectedSkillRate());
        assertEquals(10L, response.cvAnalysis().manualSkillsAddedAfterAnalysis());
        assertEquals(2L, response.cvAnalysis().zeroSkillAnalyses());
        assertEquals(4L, response.cvAnalysis().usersWhoReanalyzed());
    }

    private static final class MetricsProjectionStub implements CvAnalysisRunRepository.CvAnalysisRunMetricsProjection {
        private final long successfulRunCount;
        private final long totalProposedSkills;
        private final long totalConfirmedSkills;
        private final long totalRejectedSkills;
        private final long totalManualSkills;
        private final long zeroSkillAnalyses;
        private final long usersWhoReanalyzed;
        private final Double averageProposedSkills;

        private MetricsProjectionStub(
                long successfulRunCount,
                long totalProposedSkills,
                long totalConfirmedSkills,
                long totalRejectedSkills,
                long totalManualSkills,
                long zeroSkillAnalyses,
                long usersWhoReanalyzed,
                Double averageProposedSkills
        ) {
            this.successfulRunCount = successfulRunCount;
            this.totalProposedSkills = totalProposedSkills;
            this.totalConfirmedSkills = totalConfirmedSkills;
            this.totalRejectedSkills = totalRejectedSkills;
            this.totalManualSkills = totalManualSkills;
            this.zeroSkillAnalyses = zeroSkillAnalyses;
            this.usersWhoReanalyzed = usersWhoReanalyzed;
            this.averageProposedSkills = averageProposedSkills;
        }

        @Override
        public long getSuccessfulRunCount() {
            return successfulRunCount;
        }

        @Override
        public long getTotalProposedSkills() {
            return totalProposedSkills;
        }

        @Override
        public long getTotalConfirmedSkills() {
            return totalConfirmedSkills;
        }

        @Override
        public long getTotalRejectedSkills() {
            return totalRejectedSkills;
        }

        @Override
        public long getTotalManualSkills() {
            return totalManualSkills;
        }

        @Override
        public long getZeroSkillAnalyses() {
            return zeroSkillAnalyses;
        }

        @Override
        public long getUsersWhoReanalyzed() {
            return usersWhoReanalyzed;
        }

        @Override
        public Double getAverageProposedSkills() {
            return averageProposedSkills;
        }
    }
}

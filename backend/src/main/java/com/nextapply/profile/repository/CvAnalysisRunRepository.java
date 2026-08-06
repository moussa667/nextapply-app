package com.nextapply.profile.repository;

import com.nextapply.profile.entity.CvAnalysisRun;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CvAnalysisRunRepository extends JpaRepository<CvAnalysisRun, UUID> {

    @Query(value = """
            select
                count(*) as successfulRunCount,
                coalesce(sum(proposed_skill_count), 0) as totalProposedSkills,
                coalesce(sum(confirmed_skill_count), 0) as totalConfirmedSkills,
                coalesce(sum(rejected_skill_count), 0) as totalRejectedSkills,
                coalesce(sum(manual_skill_count), 0) as totalManualSkills,
                coalesce(sum(case when proposed_skill_count = 0 then 1 else 0 end), 0) as zeroSkillAnalyses,
                count(distinct case when reanalysis then user_id end) as usersWhoReanalyzed,
                coalesce(avg(proposed_skill_count::double precision), 0) as averageProposedSkills
            from cv_analysis_runs
            where successful = true
            """, nativeQuery = true)
    CvAnalysisRunMetricsProjection summarizeSuccessfulRuns();

    interface CvAnalysisRunMetricsProjection {
        long getSuccessfulRunCount();

        long getTotalProposedSkills();

        long getTotalConfirmedSkills();

        long getTotalRejectedSkills();

        long getTotalManualSkills();

        long getZeroSkillAnalyses();

        long getUsersWhoReanalyzed();

        Double getAverageProposedSkills();
    }
}

package com.nextapply.admin.dto;

public record AdminCvAnalysisInsightsResponse(
        long analyzedCvCount,
        double averageSuggestedSkills,
        double confirmedSkillRate,
        double rejectedSkillRate,
        long manualSkillsAddedAfterAnalysis,
        long zeroSkillAnalyses,
        long usersWhoReanalyzed
) {
}

package com.nextapply.profile.service.analysis;

import java.util.List;

public record CvAnalysisResult(
        String provider,
        String version,
        List<DetectedSkill> detectedSkills
) {
}

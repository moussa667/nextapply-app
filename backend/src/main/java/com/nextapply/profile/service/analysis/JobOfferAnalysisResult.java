package com.nextapply.profile.service.analysis;

import java.util.List;

public record JobOfferAnalysisResult(
        String provider,
        String version,
        List<String> requiredSkills,
        List<String> preferredSkills,
        String experienceRequirement,
        String contractType,
        String detectedLocation,
        List<String> primaryResponsibilities
) {
}

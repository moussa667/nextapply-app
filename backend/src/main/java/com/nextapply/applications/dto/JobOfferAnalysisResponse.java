package com.nextapply.applications.dto;

import java.util.List;
import java.util.UUID;

public record JobOfferAnalysisResponse(
        UUID cvId,
        List<String> requiredSkills,
        List<String> preferredSkills,
        List<String> matchedSkills,
        List<String> preferredMatchedSkills,
        List<String> missingSkills,
        List<String> selectedSkills,
        String analysisProvider,
        String analysisVersion,
        String experienceRequirement,
        String contractType,
        String detectedLocation,
        List<String> primaryResponsibilities,
        boolean manualFallbackRecommended
) {
}

package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationSkillAnalysis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ApplicationSkillAnalysisResponse(
        UUID id,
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
        Instant createdAt,
        Instant updatedAt
) {

    public static ApplicationSkillAnalysisResponse from(ApplicationSkillAnalysis analysis) {
        if (analysis == null) {
            return null;
        }

        return new ApplicationSkillAnalysisResponse(
                analysis.getId(),
                analysis.getCv() == null ? null : analysis.getCv().getId(),
                copy(analysis.getRequiredSkills()),
                copy(analysis.getPreferredSkills()),
                copy(analysis.getMatchedSkills()),
                copy(analysis.getPreferredMatchedSkills()),
                copy(analysis.getMissingSkills()),
                copy(analysis.getSelectedSkills()),
                analysis.getAnalysisProvider(),
                analysis.getAnalysisVersion(),
                analysis.getExperienceRequirement(),
                analysis.getContractType(),
                analysis.getDetectedLocation(),
                copy(analysis.getPrimaryResponsibilities()),
                analysis.getCreatedAt(),
                analysis.getUpdatedAt()
        );
    }

    private static List<String> copy(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }
}

package com.nextapply.profile.dto;

import com.nextapply.profile.entity.CvSkill;
import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import java.time.Instant;
import java.util.UUID;

public record CvSkillResponse(
        UUID id,
        String canonicalName,
        String displayName,
        String rawName,
        String evidenceExcerpt,
        Double confidence,
        CvSkillCategory category,
        CvSkillSourceSection sourceSection,
        String sourceSectionLabel,
        String extractionProvider,
        boolean verified,
        boolean manuallyAdded,
        Instant createdAt,
        Instant updatedAt
) {

    public static CvSkillResponse from(CvSkill skill) {
        return new CvSkillResponse(
                skill.getId(),
                skill.getCanonicalName(),
                skill.getDisplayName(),
                skill.getRawName(),
                skill.getEvidenceExcerpt(),
                skill.getConfidence(),
                skill.getCategory(),
                skill.getSourceSection(),
                skill.getSourceSectionLabel(),
                skill.getExtractionProvider(),
                skill.isVerified(),
                skill.isManuallyAdded(),
                skill.getCreatedAt(),
                skill.getUpdatedAt()
        );
    }
}

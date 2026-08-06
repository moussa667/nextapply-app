package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;

public record DetectedSkill(
        String canonicalName,
        String displayName,
        String evidenceExcerpt,
        Double confidence,
        int frequency,
        String rawName,
        CvSkillCategory category,
        CvSkillSourceSection sourceSection,
        String sourceSectionLabel,
        String provider
) {
}

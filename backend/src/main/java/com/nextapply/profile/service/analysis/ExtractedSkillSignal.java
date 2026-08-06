package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;

public record ExtractedSkillSignal(
        String rawName,
        String evidenceExcerpt,
        CvSkillCategory category,
        CvSkillSourceSection sourceSection,
        String sourceSectionLabel,
        String provider,
        double confidence
) {
}

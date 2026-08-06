package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillCategory;
import java.util.List;

public record SkillCatalogEntry(
        String canonicalName,
        List<String> aliases,
        CvSkillCategory category
) {
}

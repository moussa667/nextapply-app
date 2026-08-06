package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillSourceSection;
import java.util.List;

public record CvDocumentSection(
        CvSkillSourceSection kind,
        String title,
        List<String> lines
) {

    public String titleOrKind() {
        if (title != null && !title.isBlank()) {
            return title;
        }
        return kind == null ? "OTHER" : kind.name();
    }
}

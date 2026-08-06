package com.nextapply.profile.service.analysis;

import java.util.List;

public interface SkillExtractionProvider {

    String providerName();

    boolean isEnabled();

    List<ExtractedSkillSignal> extract(StructuredCvDocument document);
}

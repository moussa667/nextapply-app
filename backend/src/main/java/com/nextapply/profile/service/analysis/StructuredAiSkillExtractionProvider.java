package com.nextapply.profile.service.analysis;

import com.nextapply.profile.config.AnalysisProperties;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

@Service
@Order(0)
public class StructuredAiSkillExtractionProvider implements SkillExtractionProvider {

    private final AnalysisProperties analysisProperties;

    public StructuredAiSkillExtractionProvider(AnalysisProperties analysisProperties) {
        this.analysisProperties = analysisProperties;
    }

    @Override
    public String providerName() {
        return "structured-ai";
    }

    @Override
    public boolean isEnabled() {
        return analysisProperties.getAi().isEnabled();
    }

    @Override
    public List<ExtractedSkillSignal> extract(StructuredCvDocument document) {
        return List.of();
    }
}

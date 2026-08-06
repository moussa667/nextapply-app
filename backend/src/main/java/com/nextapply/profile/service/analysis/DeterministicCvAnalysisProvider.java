package com.nextapply.profile.service.analysis;

import com.nextapply.profile.config.AnalysisProperties;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DeterministicCvAnalysisProvider implements CvAnalysisProvider {

    private static final String VERSION = "open-vocabulary-v1";

    private final OpenVocabularySkillExtractor openVocabularySkillExtractor;
    private final AnalysisProperties analysisProperties;

    public DeterministicCvAnalysisProvider(
            OpenVocabularySkillExtractor openVocabularySkillExtractor,
            AnalysisProperties analysisProperties
    ) {
        this.openVocabularySkillExtractor = openVocabularySkillExtractor;
        this.analysisProperties = analysisProperties;
    }

    @Override
    public CvAnalysisResult analyze(String extractedText) {
        List<DetectedSkill> detectedSkills = openVocabularySkillExtractor.extract(extractedText);
        return new CvAnalysisResult(resolveProviderName(), VERSION, detectedSkills);
    }

    private String resolveProviderName() {
        String provider = analysisProperties.getProvider();
        return provider == null || provider.isBlank() ? "deterministic" : provider;
    }
}

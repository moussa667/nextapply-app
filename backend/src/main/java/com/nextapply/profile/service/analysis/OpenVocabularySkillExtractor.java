package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import com.nextapply.shared.text.SkillTextSupport;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class OpenVocabularySkillExtractor {

    private static final Set<CvSkillSourceSection> ALLOWED_SOURCE_SECTIONS = EnumSet.of(
            CvSkillSourceSection.SKILLS,
            CvSkillSourceSection.SUMMARY
    );

    private final StructuredCvDocumentParser structuredCvDocumentParser;
    private final List<SkillExtractionProvider> skillExtractionProviders;
    private final SkillCatalogService skillCatalogService;
    private final SkillEvidenceValidator skillEvidenceValidator;

    public OpenVocabularySkillExtractor(
            StructuredCvDocumentParser structuredCvDocumentParser,
            List<SkillExtractionProvider> skillExtractionProviders,
            SkillCatalogService skillCatalogService,
            SkillEvidenceValidator skillEvidenceValidator
    ) {
        this.structuredCvDocumentParser = structuredCvDocumentParser;
        this.skillExtractionProviders = skillExtractionProviders;
        this.skillCatalogService = skillCatalogService;
        this.skillEvidenceValidator = skillEvidenceValidator;
    }

    public List<DetectedSkill> extract(String extractedText) {
        StructuredCvDocument document = structuredCvDocumentParser.parse(extractedText);
        if (document.sections().isEmpty()) {
            return List.of();
        }

        Map<String, AggregatedSignal> aggregatedSignals = new LinkedHashMap<>();

        for (SkillExtractionProvider provider : skillExtractionProviders) {
            if (!provider.isEnabled()) {
                continue;
            }

            for (ExtractedSkillSignal signal : provider.extract(document)) {
                if (!isAllowedSourceSection(signal.sourceSection())) {
                    continue;
                }

                String rawName = skillEvidenceValidator.normalizeSkillName(signal.rawName());
                if (!skillEvidenceValidator.isAcceptedSkillName(rawName, signal.sourceSection())) {
                    continue;
                }

                SkillCatalogService.CatalogSkillMatch catalogMatch = skillCatalogService.resolveCatalogMatch(rawName)
                        .orElse(null);
                String displayName = catalogMatch == null ? formatOpenSkillLabel(rawName) : catalogMatch.canonicalName();
                String canonicalName = catalogMatch == null ? displayName : catalogMatch.canonicalName();
                String evidence = skillEvidenceValidator.normalizeEvidence(signal.evidenceExcerpt());
                CvSkillCategory category = catalogMatch != null && catalogMatch.category() != null
                        ? catalogMatch.category()
                        : defaultCategory(signal.category());
                String key = normalizeKey(canonicalName);

                AggregatedSignal accumulator = aggregatedSignals.computeIfAbsent(
                        key,
                        ignored -> new AggregatedSignal(canonicalName, displayName, rawName, category)
                );
                accumulator.absorb(signal, evidence, rawName);
            }
        }

        return aggregatedSignals.values().stream()
                .map(AggregatedSignal::toDetectedSkill)
                .sorted((left, right) -> {
                    int frequency = Integer.compare(right.frequency(), left.frequency());
                    if (frequency != 0) {
                        return frequency;
                    }
                    return left.displayName().compareToIgnoreCase(right.displayName());
                })
                .toList();
    }

    private boolean isAllowedSourceSection(CvSkillSourceSection sourceSection) {
        return sourceSection != null && ALLOWED_SOURCE_SECTIONS.contains(sourceSection);
    }

    private CvSkillCategory defaultCategory(CvSkillCategory category) {
        return category == null ? CvSkillCategory.OTHER : category;
    }

    private String formatOpenSkillLabel(String rawName) {
        String normalized = SkillTextSupport.normalizePlainText(rawName);
        if (normalized == null) {
            return null;
        }

        if (normalized.matches(".*[A-Z#/.+].*")) {
            return normalized;
        }

        List<String> words = new ArrayList<>();
        for (String word : normalized.split("\\s+")) {
            if (word.isBlank()) {
                continue;
            }
            words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase(Locale.ROOT));
        }
        return String.join(" ", words);
    }

    private String normalizeKey(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9#+/. ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static final class AggregatedSignal {

        private final String canonicalName;
        private final String displayName;
        private final String rawName;
        private CvSkillCategory category;
        private CvSkillSourceSection sourceSection;
        private String sourceSectionLabel;
        private String evidenceExcerpt;
        private String provider;
        private double confidence;
        private int frequency;

        private AggregatedSignal(
                String canonicalName,
                String displayName,
                String rawName,
                CvSkillCategory category
        ) {
            this.canonicalName = canonicalName;
            this.displayName = displayName;
            this.rawName = rawName;
            this.category = category;
        }

        private void absorb(ExtractedSkillSignal signal, String normalizedEvidence, String normalizedRawName) {
            frequency++;
            confidence = Math.max(confidence, signal.confidence());

            if (provider == null) {
                provider = signal.provider();
            }

            if (category == null || category == CvSkillCategory.OTHER) {
                category = signal.category();
            }

            if (shouldReplaceSource(signal.sourceSection(), sourceSection)) {
                sourceSection = signal.sourceSection();
                sourceSectionLabel = signal.sourceSectionLabel();
            }

            if (shouldReplaceEvidence(normalizedEvidence, evidenceExcerpt, signal.sourceSection(), sourceSection)) {
                evidenceExcerpt = normalizedEvidence;
            }
        }

        private DetectedSkill toDetectedSkill() {
            return new DetectedSkill(
                    canonicalName,
                    displayName,
                    evidenceExcerpt,
                    Math.min(1.0d, confidence),
                    frequency,
                    rawName,
                    category == null ? CvSkillCategory.OTHER : category,
                    sourceSection,
                    sourceSectionLabel,
                    provider
            );
        }

        private boolean shouldReplaceSource(CvSkillSourceSection candidate, CvSkillSourceSection current) {
            if (candidate == null) {
                return false;
            }
            if (current == null) {
                return true;
            }
            return sectionPriority(candidate) > sectionPriority(current);
        }

        private boolean shouldReplaceEvidence(
                String candidateEvidence,
                String currentEvidence,
                CvSkillSourceSection candidateSection,
                CvSkillSourceSection currentSection
        ) {
            if (candidateEvidence == null || candidateEvidence.isBlank()) {
                return false;
            }
            if (currentEvidence == null || currentEvidence.isBlank()) {
                return true;
            }
            int sectionDelta = Integer.compare(sectionPriority(candidateSection), sectionPriority(currentSection));
            if (sectionDelta > 0) {
                return true;
            }
            return candidateEvidence.length() < currentEvidence.length();
        }

        private int sectionPriority(CvSkillSourceSection section) {
            return switch (section == null ? CvSkillSourceSection.OTHER : section) {
                case SKILLS -> 100;
                case LANGUAGES -> 90;
                case CERTIFICATIONS -> 85;
                case HEADER -> 80;
                case PROJECTS -> 75;
                case SUMMARY -> 70;
                case EXPERIENCE -> 60;
                case EDUCATION -> 40;
                case OTHER -> 30;
            };
        }
    }
}

package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import com.nextapply.shared.text.SkillTextSupport;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

@Service
@Order(100)
public class SectionBasedFallbackSkillExtractionProvider implements SkillExtractionProvider {

    private static final Pattern BULLET_PREFIX_PATTERN = Pattern.compile("^\\s*[\\u2022\\-–—]+\\s*");
    private static final Pattern LIST_SPLIT_PATTERN = Pattern.compile("\\s*(?:,|;|\\||•|·|\\u2022)\\s*");
    private static final Pattern SOFT_SPLIT_PATTERN = Pattern.compile("\\s+(?:et|and)\\s+");
    private static final Pattern URL_OR_EMAIL_PATTERN = Pattern.compile("(?i)(?:https?://|www\\.|\\b\\S+@\\S+\\b)");
    private static final Pattern OPEN_VOCAB_PREFIX_PATTERN = Pattern.compile(
            "(?i)^(?:ma[iî]trise de|maitrise de|connaissance de|connaissances de|experience avec|expérience avec|experience en|expérience en|notions de|bases en|knowledge of|experience with|proficient in|familiar with|using|avec|en|sur)\\s+"
    );

    private final SkillCatalogService skillCatalogService;
    private final SkillEvidenceValidator skillEvidenceValidator;

    public SectionBasedFallbackSkillExtractionProvider(
            SkillCatalogService skillCatalogService,
            SkillEvidenceValidator skillEvidenceValidator
    ) {
        this.skillCatalogService = skillCatalogService;
        this.skillEvidenceValidator = skillEvidenceValidator;
    }

    @Override
    public String providerName() {
        return "section-fallback";
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public List<ExtractedSkillSignal> extract(StructuredCvDocument document) {
        List<ExtractedSkillSignal> signals = new ArrayList<>();

        for (CvDocumentSection section : document.sections()) {
            if (!isSupportedSection(section.kind())) {
                continue;
            }

            for (String line : section.lines()) {
                if (line == null || line.isBlank()) {
                    continue;
                }

                if (isStructuredSection(section.kind())) {
                    signals.addAll(extractStructuredCandidates(section, line));
                }

                if (isNarrativeSection(section.kind())) {
                    signals.addAll(extractNarrativeCandidates(section, line));
                }
            }
        }

        return List.copyOf(signals);
    }

    private boolean isSupportedSection(CvSkillSourceSection section) {
        return isStructuredSection(section) || isNarrativeSection(section);
    }

    private List<ExtractedSkillSignal> extractStructuredCandidates(CvDocumentSection section, String line) {
        String normalizedLine = SkillTextSupport.normalizePlainText(line);
        if (normalizedLine == null || URL_OR_EMAIL_PATTERN.matcher(normalizedLine).find()) {
            return List.of();
        }

        String candidateLine = BULLET_PREFIX_PATTERN.matcher(normalizedLine).replaceFirst("").trim();
        if (candidateLine.isBlank()) {
            return List.of();
        }

        if (candidateLine.contains(":")) {
            String[] parts = candidateLine.split(":", 2);
            if (parts.length == 2 && (looksLikeSectionLabel(parts[0]) || looksLikeStructuredSkillLine(parts[1]))) {
                candidateLine = parts[1].trim();
            }
        }

        List<String> rawCandidates = splitStructuredLine(candidateLine);
        List<ExtractedSkillSignal> signals = new ArrayList<>();

        for (String rawCandidate : rawCandidates) {
            for (String variant : expandCompositeCandidate(rawCandidate)) {
                String cleaned = cleanOpenVocabularyCandidate(variant);
                if (!skillEvidenceValidator.isAcceptedSkillName(cleaned, section.kind())) {
                    continue;
                }

                signals.add(new ExtractedSkillSignal(
                        cleaned,
                        cleaned,
                        inferCategory(cleaned, section.kind()),
                        section.kind(),
                        section.title(),
                        providerName(),
                        baseConfidence(section.kind())
                ));
            }
        }

        return signals;
    }

    private List<ExtractedSkillSignal> extractNarrativeCandidates(CvDocumentSection section, String line) {
        String normalizedLine = SkillTextSupport.normalizePlainText(line);
        if (normalizedLine == null || URL_OR_EMAIL_PATTERN.matcher(normalizedLine).find()) {
            return List.of();
        }

        Set<ExtractedSkillSignal> signals = new LinkedHashSet<>();

        for (DetectedSkill detectedSkill : skillCatalogService.detectSkills(normalizedLine)) {
            signals.add(new ExtractedSkillSignal(
                    detectedSkill.displayName(),
                    detectedSkill.evidenceExcerpt(),
                    detectedSkill.category(),
                    section.kind(),
                    section.title(),
                    providerName(),
                    Math.max(0.62d, detectedSkill.confidence() == null ? 0.62d : detectedSkill.confidence())
            ));
        }

        return List.copyOf(signals);
    }

    private List<String> splitStructuredLine(String line) {
        Set<String> values = new LinkedHashSet<>();
        for (String strongPart : LIST_SPLIT_PATTERN.split(line)) {
            String normalizedStrongPart = SkillTextSupport.normalizePlainText(strongPart);
            if (normalizedStrongPart == null) {
                continue;
            }

            if (looksLikeKnownCombinedSkill(normalizedStrongPart)) {
                values.add(normalizedStrongPart);
                continue;
            }

            String[] softParts = SOFT_SPLIT_PATTERN.split(normalizedStrongPart);
            if (softParts.length > 1) {
                values.addAll(Arrays.asList(softParts));
            } else {
                values.add(normalizedStrongPart);
            }
        }
        return values.stream()
                .map(SkillTextSupport::normalizePlainText)
                .filter(value -> value != null && !value.isBlank())
                .toList();
    }

    private List<String> expandCompositeCandidate(String rawCandidate) {
        String normalized = SkillTextSupport.normalizePlainText(rawCandidate);
        if (normalized == null) {
            return List.of();
        }

        if (looksLikeKnownCombinedSkill(normalized)) {
            return List.of(normalized);
        }

        if (!normalized.contains("/")) {
            return List.of(normalized);
        }

        String[] parts = normalized.split("\\s*/\\s*");
        if (parts.length < 2 || parts.length > 3) {
            return List.of(normalized);
        }

        List<String> values = new ArrayList<>();
        for (String part : parts) {
            String cleaned = SkillTextSupport.normalizePlainText(part);
            if (cleaned != null && !cleaned.isBlank()) {
                values.add(cleaned);
            }
        }

        return values.isEmpty() ? List.of(normalized) : List.copyOf(values);
    }

    private String cleanOpenVocabularyCandidate(String rawCandidate) {
        String normalized = SkillTextSupport.normalizePlainText(rawCandidate);
        if (normalized == null) {
            return null;
        }

        normalized = OPEN_VOCAB_PREFIX_PATTERN.matcher(normalized).replaceFirst("");
        normalized = normalized.replaceFirst("(?i)^notions?\\s+", "");
        normalized = normalized.replaceFirst("(?i)^bases?\\s+", "");
        normalized = normalized.replaceFirst("(?i)^outils?\\s+", "");
        normalized = normalized.replaceFirst("(?i)^technologies?\\s+", "");
        normalized = normalized.replaceFirst("(?i)^skills?\\s+", "");
        normalized = normalized.replaceFirst("(?i)^comp[eé]tences?\\s+", "");

        return SkillTextSupport.normalizePlainText(normalized);
    }

    private boolean isStructuredSection(CvSkillSourceSection section) {
        return section == CvSkillSourceSection.SKILLS;
    }

    private boolean isNarrativeSection(CvSkillSourceSection section) {
        return section == CvSkillSourceSection.SUMMARY;
    }

    private boolean looksLikeStructuredSkillLine(String line) {
        int separators = count(line, ',') + count(line, '|') + count(line, '/');
        return separators >= 2 || line.contains(":");
    }

    private boolean looksLikeSectionLabel(String value) {
        String normalized = skillEvidenceValidator.normalizeKey(value);
        if (normalized.isBlank()) {
            return false;
        }

        return normalized.split(" ").length <= 4
                && !skillEvidenceValidator.isAcceptedSkillName(value, CvSkillSourceSection.SKILLS);
    }

    private boolean looksLikeKnownCombinedSkill(String rawValue) {
        return skillCatalogService.resolveCatalogMatch(rawValue).isPresent();
    }

    private CvSkillCategory inferCategory(String rawName, CvSkillSourceSection section) {
        return skillCatalogService.resolveCatalogMatch(rawName)
                .map(SkillCatalogService.CatalogSkillMatch::category)
                .orElseGet(() -> inferUnknownCategory(rawName, section));
    }

    private CvSkillCategory inferUnknownCategory(String rawName, CvSkillSourceSection section) {
        if (section == CvSkillSourceSection.LANGUAGES) {
            return CvSkillCategory.LANGUAGE;
        }
        if (section == CvSkillSourceSection.CERTIFICATIONS) {
            return CvSkillCategory.CERTIFICATION;
        }

        String key = skillEvidenceValidator.normalizeKey(rawName);
        if (key.matches(".*\\b(sql|postgresql|mysql|oracle|mongodb|power bi|tableau)\\b.*")) {
            return CvSkillCategory.DATABASE;
        }
        if (key.matches(".*\\b(aws|azure|gcp|cloud)\\b.*")) {
            return CvSkillCategory.CLOUD;
        }
        if (key.matches(".*\\b(scrum|agile|kanban|lean|itil|ci cd|cicd)\\b.*")) {
            return CvSkillCategory.METHODOLOGY;
        }
        if (key.matches(".*\\b(api|apis|rest|microservices|soa|event driven|mvc|mvvm)\\b.*")) {
            return CvSkillCategory.ARCHITECTURE;
        }
        if (key.matches(".*\\b(jira|figma|salesforce|hubspot|sap|excel|wireshark|cisco|docker|git|photoshop|canva)\\b.*")) {
            return CvSkillCategory.TOOL;
        }
        if (key.matches(".*\\b(java|python|javascript|typescript|c#|php|go|swift|kotlin|html|css|sql)\\b.*")) {
            return CvSkillCategory.LANGUAGE;
        }
        if (key.matches(".*\\b(react|angular|vue|spring|django|laravel|blazor|asp net core|symfony)\\b.*")) {
            return CvSkillCategory.FRAMEWORK;
        }
        if (key.matches(".*\\b(node js|dotnet|\\.net|kubernetes|kafka|stripe)\\b.*")) {
            return CvSkillCategory.PLATFORM;
        }
        return CvSkillCategory.DOMAIN;
    }

    private double baseConfidence(CvSkillSourceSection section) {
        return switch (section) {
            case SKILLS -> 0.96d;
            case LANGUAGES, CERTIFICATIONS -> 0.92d;
            case HEADER -> 0.82d;
            case PROJECTS -> 0.78d;
            case SUMMARY -> 0.74d;
            case EXPERIENCE -> 0.7d;
            default -> 0.66d;
        };
    }

    private int count(String value, char target) {
        int matches = 0;
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) == target) {
                matches++;
            }
        }
        return matches;
    }
}

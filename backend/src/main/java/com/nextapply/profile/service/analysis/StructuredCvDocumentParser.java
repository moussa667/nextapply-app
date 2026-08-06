package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillSourceSection;
import com.nextapply.shared.text.SkillTextSupport;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class StructuredCvDocumentParser {

    private static final Map<String, CvSkillSourceSection> HEADING_KINDS = buildHeadingKinds();

    public StructuredCvDocument parse(String extractedText) {
        String normalizedText = SkillTextSupport.normalizePlainText(extractedText);
        if (normalizedText == null) {
            return new StructuredCvDocument("", List.of());
        }

        List<CvDocumentSection> sections = new ArrayList<>();
        CvSkillSourceSection currentKind = CvSkillSourceSection.HEADER;
        String currentTitle = "Header";
        List<String> currentLines = new ArrayList<>();

        for (String rawLine : normalizedText.split("\\n")) {
            String line = SkillTextSupport.normalizePlainText(rawLine);
            if (line == null) {
                continue;
            }

            CvSkillSourceSection headingKind = detectHeadingKind(line);
            if (headingKind != null) {
                if (!currentLines.isEmpty()) {
                    sections.add(new CvDocumentSection(currentKind, currentTitle, List.copyOf(currentLines)));
                }
                currentKind = headingKind;
                currentTitle = trimHeading(line);
                currentLines = new ArrayList<>();
                continue;
            }

            currentLines.add(line);
        }

        if (!currentLines.isEmpty()) {
            sections.add(new CvDocumentSection(currentKind, currentTitle, List.copyOf(currentLines)));
        }

        if (sections.isEmpty()) {
            sections = List.of(new CvDocumentSection(CvSkillSourceSection.OTHER, "Document", List.of(normalizedText)));
        }

        return new StructuredCvDocument(normalizedText, List.copyOf(sections));
    }

    private CvSkillSourceSection detectHeadingKind(String line) {
        String normalized = normalizeHeading(line);
        if (normalized == null) {
            return null;
        }

        CvSkillSourceSection explicitKind = HEADING_KINDS.get(normalized);
        if (explicitKind != null) {
            return explicitKind;
        }

        return null;
    }

    private String trimHeading(String line) {
        return line.replaceFirst("\\s*[:：]\\s*$", "").trim();
    }

    private String normalizeHeading(String line) {
        String trimmed = line == null ? null : line.trim();
        if (trimmed == null || trimmed.isBlank() || trimmed.length() > 80) {
            return null;
        }

        if (trimmed.startsWith("-") || trimmed.startsWith("•")) {
            return null;
        }

        String normalized = Normalizer.normalize(trimmed, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();

        return normalized.isBlank() ? null : normalized;
    }

    private static Map<String, CvSkillSourceSection> buildHeadingKinds() {
        Map<String, CvSkillSourceSection> values = new LinkedHashMap<>();

        register(values, CvSkillSourceSection.SUMMARY,
                "profil",
                "profile",
                "resume",
                "summary",
                "about",
                "professional summary");
        register(values, CvSkillSourceSection.EXPERIENCE,
                "experience",
                "experience professionnelle",
                "experiences professionnelles",
                "professional experience",
                "work experience",
                "employment history");
        register(values, CvSkillSourceSection.SKILLS,
                "competences",
                "competences techniques",
                "competences clefs",
                "skills",
                "technical skills",
                "core skills",
                "hard skills",
                "technologies",
                "stack");
        register(values, CvSkillSourceSection.PROJECTS,
                "projets",
                "projects",
                "project experience");
        register(values, CvSkillSourceSection.EDUCATION,
                "formation",
                "education",
                "academic background");
        register(values, CvSkillSourceSection.CERTIFICATIONS,
                "certifications",
                "certification",
                "licenses",
                "licences");
        register(values, CvSkillSourceSection.LANGUAGES,
                "langues",
                "languages");

        return Map.copyOf(values);
    }

    private static void register(
            Map<String, CvSkillSourceSection> values,
            CvSkillSourceSection kind,
            String... headings
    ) {
        for (String heading : headings) {
            values.put(heading, kind);
        }
    }
}

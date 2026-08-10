package com.nextapply.profile.service.analysis;

import com.nextapply.profile.config.AnalysisProperties;
import com.nextapply.shared.text.SkillTextSupport;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class DeterministicJobOfferAnalysisProvider implements JobOfferAnalysisProvider {

    private static final String VERSION = "deterministic-v1";
    private static final Pattern EXPERIENCE_PATTERN =
            Pattern.compile("(?i)\\b(\\d+)\\+?\\s*(?:ans|annees|années|years?)\\b");
    private static final Pattern PARENTHETICAL_LIST_PATTERN = Pattern.compile("\\(([^)]{1,240})\\)");

    private final SkillCatalogService skillCatalogService;
    private final AnalysisProperties analysisProperties;

    public DeterministicJobOfferAnalysisProvider(
            SkillCatalogService skillCatalogService,
            AnalysisProperties analysisProperties
    ) {
        this.skillCatalogService = skillCatalogService;
        this.analysisProperties = analysisProperties;
    }

    @Override
    public JobOfferAnalysisResult analyze(String jobDescription) {
        String normalizedDescription = SkillTextSupport.normalizePlainText(jobDescription);
        List<String> detectedSkills = detectCanonicalSkills(normalizedDescription);
        if (detectedSkills.isEmpty()) {
            return new JobOfferAnalysisResult(
                    resolveProviderName(),
                    VERSION,
                    List.of(),
                    List.of(),
                    resolveExperienceRequirement(normalizedDescription),
                    resolveContractType(normalizedDescription),
                    resolveLocation(normalizedDescription),
                    resolveResponsibilities(normalizedDescription)
            );
        }

        Set<String> required = new LinkedHashSet<>();
        Set<String> preferred = new LinkedHashSet<>();

        for (String line : normalizedDescription.split("\\n+")) {
            String normalizedLine = line.toLowerCase(Locale.ROOT);
            List<String> lineSkills = detectCanonicalSkills(line);
            if (lineSkills.isEmpty()) {
                continue;
            }

            if (isPreferredLine(normalizedLine)) {
                preferred.addAll(lineSkills);
                continue;
            }

            if (isRequiredLine(normalizedLine)) {
                required.addAll(lineSkills);
                continue;
            }

            if (isTitleLikeSkillLine(normalizedLine, lineSkills) || isTechnologyStackLine(normalizedLine, lineSkills)) {
                required.addAll(lineSkills);
            }
        }

        // Lines that mention a single skill (e.g. one bullet per skill under a "Backend Skills"
        // heading) don't trip the required/preferred/stack-line heuristics above and would
        // otherwise be silently dropped even though detectCanonicalSkills() found them in the
        // full text. Any detected skill not already classified falls back to required, matching
        // the pre-existing whole-offer fallback below.
        Set<String> classified = new LinkedHashSet<>(required);
        classified.addAll(preferred);
        for (String skill : detectedSkills) {
            if (!classified.contains(skill)) {
                required.add(skill);
            }
        }

        preferred.removeAll(required);

        return new JobOfferAnalysisResult(
                resolveProviderName(),
                VERSION,
                List.copyOf(required),
                List.copyOf(preferred),
                resolveExperienceRequirement(normalizedDescription),
                resolveContractType(normalizedDescription),
                resolveLocation(normalizedDescription),
                resolveResponsibilities(normalizedDescription)
        );
    }

    private List<String> detectCanonicalSkills(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        Set<String> canonicalSkills = new LinkedHashSet<>();
        skillCatalogService.detectSkills(text)
                .forEach(skill -> canonicalSkills.add(skill.canonicalName()));

        for (String fragment : extractTechnologyFragments(text)) {
            skillCatalogService.resolveCatalogMatch(fragment)
                    .ifPresent(match -> canonicalSkills.add(match.canonicalName()));
        }

        return List.copyOf(canonicalSkills);
    }

    private List<String> extractTechnologyFragments(String text) {
        Set<String> fragments = new LinkedHashSet<>();
        collectFragments(fragments, text);

        Matcher matcher = PARENTHETICAL_LIST_PATTERN.matcher(text);
        while (matcher.find()) {
            collectFragments(fragments, matcher.group(1));
        }

        return List.copyOf(fragments);
    }

    private void collectFragments(Set<String> fragments, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return;
        }

        for (String fragment : rawValue.split("[,;]")) {
            String normalized = normalizeFragment(fragment);
            if (normalized != null) {
                fragments.add(normalized);
            }
        }
    }

    private String normalizeFragment(String fragment) {
        String normalized = SkillTextSupport.normalizePlainText(fragment);
        if (normalized == null) {
            return null;
        }

        int colonIndex = normalized.lastIndexOf(':');
        if (colonIndex >= 0 && colonIndex + 1 < normalized.length()) {
            normalized = normalized.substring(colonIndex + 1).trim();
        }

        normalized = normalized
                .replaceAll("^[^\\p{Alnum}.#+/]+", "")
                .replaceAll("[^\\p{Alnum}.#+/]+$", "")
                .trim();

        return normalized.isBlank() ? null : normalized;
    }

    private boolean isRequiredLine(String normalizedLine) {
        return normalizedLine.contains("required")
                || normalizedLine.contains("must have")
                || normalizedLine.contains("must-have")
                || normalizedLine.contains("obligatoire")
                || normalizedLine.contains("indispensable")
                || normalizedLine.contains("necessaire")
                || normalizedLine.contains("nécessaire")
                || normalizedLine.contains("maitrise")
                || normalizedLine.contains("maîtrise");
    }

    private boolean isPreferredLine(String normalizedLine) {
        return normalizedLine.contains("nice to have")
                || normalizedLine.contains("plus")
                || normalizedLine.contains("preferred")
                || normalizedLine.contains("apprecie")
                || normalizedLine.contains("apprécie")
                || normalizedLine.contains("souhaite")
                || normalizedLine.contains("bonus");
    }

    private boolean isTitleLikeSkillLine(String normalizedLine, List<String> lineSkills) {
        if (lineSkills.isEmpty()) {
            return false;
        }

        int wordCount = normalizedLine.trim().isBlank() ? 0 : normalizedLine.trim().split("\\s+").length;
        if (wordCount > 10) {
            return false;
        }

        return normalizedLine.startsWith("developpeur")
                || normalizedLine.startsWith("développeur")
                || normalizedLine.startsWith("ingenieur")
                || normalizedLine.startsWith("ingénieur")
                || normalizedLine.startsWith("developer")
                || normalizedLine.startsWith("software engineer")
                || normalizedLine.startsWith("full-stack")
                || normalizedLine.startsWith("full stack");
    }

    private boolean isTechnologyStackLine(String normalizedLine, List<String> lineSkills) {
        if (lineSkills.size() < 2) {
            return false;
        }

        int wordCount = normalizedLine.trim().isBlank() ? 0 : normalizedLine.trim().split("\\s+").length;
        if (wordCount <= 18) {
            return true;
        }

        return normalizedLine.contains("environnement technique")
                || normalizedLine.contains("stack")
                || normalizedLine.contains("technologies")
                || normalizedLine.contains("technologie")
                || normalizedLine.contains("outils")
                || normalizedLine.contains("tooling")
                || normalizedLine.contains("tech stack")
                || normalizedLine.contains("(")
                || normalizedLine.contains(",");
    }

    private String resolveExperienceRequirement(String description) {
        if (description == null) {
            return null;
        }

        Matcher matcher = EXPERIENCE_PATTERN.matcher(description);
        if (!matcher.find()) {
            return null;
        }

        return matcher.group().trim();
    }

    private String resolveContractType(String description) {
        if (description == null) {
            return null;
        }

        String normalized = description.toLowerCase(Locale.ROOT);
        if (normalized.contains("freelance")) {
            return "Freelance";
        }
        if (normalized.contains("alternance")) {
            return "Alternance";
        }
        if (normalized.contains("stage") || normalized.contains("internship")) {
            return "Stage";
        }
        if (normalized.contains("cdd")) {
            return "CDD";
        }
        if (normalized.contains("cdi")) {
            return "CDI";
        }
        if (normalized.contains("part-time")) {
            return "Part-time";
        }
        if (normalized.contains("full-time")) {
            return "Full-time";
        }
        return null;
    }

    private String resolveLocation(String description) {
        if (description == null) {
            return null;
        }

        for (String line : description.split("\\n+")) {
            String normalized = line.toLowerCase(Locale.ROOT);
            if (normalized.contains("remote")) {
                return "Remote";
            }
            if (normalized.contains("hybrid")) {
                return "Hybrid";
            }
            if (normalized.contains("on-site") || normalized.contains("onsite")) {
                return "On-site";
            }
            if (normalized.startsWith("location")
                    || normalized.startsWith("localisation")
                    || normalized.startsWith("based in")) {
                return trimColonSuffix(line);
            }
        }

        return null;
    }

    private List<String> resolveResponsibilities(String description) {
        if (description == null) {
            return List.of();
        }

        List<String> responsibilities = new ArrayList<>();
        for (String line : description.split("\\n+")) {
            String trimmed = SkillTextSupport.normalizePlainText(line);
            if (trimmed == null) {
                continue;
            }

            String normalized = trimmed.toLowerCase(Locale.ROOT);
            if (normalized.startsWith("- ")
                    || normalized.startsWith("•")
                    || normalized.contains("responsibil")
                    || normalized.contains("mission")
                    || normalized.startsWith("develop")
                    || normalized.startsWith("concevoir")
                    || normalized.startsWith("build")
                    || normalized.startsWith("maintain")
                    || normalized.startsWith("participer")
                    || normalized.startsWith("contribuer")) {
                responsibilities.add(trimmed);
            }

            if (responsibilities.size() == 3) {
                break;
            }
        }

        return List.copyOf(responsibilities);
    }

    private String trimColonSuffix(String line) {
        int separatorIndex = line.indexOf(':');
        if (separatorIndex >= 0 && separatorIndex + 1 < line.length()) {
            return SkillTextSupport.normalizePlainText(line.substring(separatorIndex + 1));
        }
        return SkillTextSupport.normalizePlainText(line);
    }

    private String resolveProviderName() {
        String provider = analysisProperties.getProvider();
        return provider == null || provider.isBlank() ? "deterministic" : provider;
    }
}

package com.nextapply.profile.service.analysis;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nextapply.profile.enums.CvSkillCategory;
import com.nextapply.profile.enums.CvSkillSourceSection;
import com.nextapply.shared.text.SkillTextSupport;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SkillCatalogService {

    private static final Pattern URL_OR_HANDLE_PATTERN = Pattern.compile(
            "(?i)(?:https?://|www\\.|linkedin\\.com|github\\.com|gitlab\\.com|\\b\\S+@\\S+\\b)"
    );
    private static final Pattern LEADING_DECORATION_PATTERN = Pattern.compile("^[\\u2022\\-–—|,;:/]+\\s*");
    private static final Pattern TRAILING_DECORATION_PATTERN = Pattern.compile("\\s*[\\u2022\\-–—|,;:/.]+$");

    private final List<CatalogPattern> patterns;
    private final Map<String, String> aliasToCanonical;
    private final Map<String, CvSkillCategory> canonicalToCategory;

    public SkillCatalogService(ObjectMapper objectMapper) {
        List<SkillCatalogEntry> entries = loadEntries(objectMapper);
        List<CatalogPattern> loadedPatterns = new ArrayList<>();
        Map<String, String> loadedAliasToCanonical = new LinkedHashMap<>();
        Map<String, CvSkillCategory> loadedCanonicalToCategory = new LinkedHashMap<>();

        for (SkillCatalogEntry entry : entries) {
            if (entry.canonicalName() == null || entry.canonicalName().isBlank()) {
                continue;
            }

            Set<String> aliases = new LinkedHashSet<>();
            aliases.add(entry.canonicalName());
            if (entry.aliases() != null) {
                aliases.addAll(entry.aliases());
            }

            List<String> searchKeys = aliases.stream()
                    .map(this::toSearchKey)
                    .filter(value -> value != null && !value.isBlank())
                    .distinct()
                    .toList();

            if (searchKeys.isEmpty()) {
                continue;
            }

            String canonicalName = SkillTextSupport.normalizeSkillLabel(entry.canonicalName());
            loadedPatterns.add(new CatalogPattern(canonicalName, searchKeys));
            loadedCanonicalToCategory.putIfAbsent(canonicalName, entry.category());
            for (String alias : searchKeys) {
                loadedAliasToCanonical.putIfAbsent(alias, canonicalName);
            }
        }

        this.patterns = List.copyOf(loadedPatterns);
        this.aliasToCanonical = Map.copyOf(loadedAliasToCanonical);
        this.canonicalToCategory = Map.copyOf(loadedCanonicalToCategory);
    }

    public String normalizeSkillLabel(String rawSkill) {
        String normalized = SkillTextSupport.normalizeSkillLabel(rawSkill);
        if (normalized == null) {
            return null;
        }

        String searchKey = toSearchKey(normalized);
        if (searchKey == null) {
            return normalized;
        }

        return aliasToCanonical.getOrDefault(searchKey, normalized);
    }

    public java.util.Optional<CatalogSkillMatch> resolveCatalogMatch(String rawSkill) {
        String normalized = SkillTextSupport.normalizeSkillLabel(rawSkill);
        if (normalized == null) {
            return java.util.Optional.empty();
        }

        String searchKey = toSearchKey(normalized);
        if (searchKey == null) {
            return java.util.Optional.empty();
        }

        String canonicalName = aliasToCanonical.get(searchKey);
        if (canonicalName == null) {
            return java.util.Optional.empty();
        }

        return java.util.Optional.of(new CatalogSkillMatch(canonicalName, canonicalToCategory.get(canonicalName)));
    }

    public List<DetectedSkill> detectSkills(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        String[] chunks = text.split("\\n+");
        Map<String, DetectionAccumulator> detections = new LinkedHashMap<>();

        for (String chunk : chunks) {
            for (String segment : splitChunk(chunk)) {
                String candidate = normalizeForMatching(segment);
                if (candidate == null) {
                    continue;
                }

                String searchKey = toSearchKey(candidate);
                if (searchKey == null || searchKey.isBlank()) {
                    continue;
                }

                String evidence = toEvidenceExcerpt(candidate);

                for (CatalogPattern pattern : patterns) {
                    if (!pattern.matches(searchKey)) {
                        continue;
                    }

                    int evidenceScore = pattern.score(searchKey, evidence);
                    DetectionAccumulator accumulator = detections.computeIfAbsent(
                            pattern.canonicalName(),
                            ignored -> new DetectionAccumulator(
                                    pattern.canonicalName(),
                                    canonicalToCategory.get(pattern.canonicalName()),
                                    evidence,
                                    evidenceScore
                            )
                    );
                    accumulator.increment();
                    accumulator.considerEvidence(evidence, evidenceScore);
                }
            }
        }

        return detections.values().stream()
                .filter(accumulator -> accumulator.firstEvidence() != null && !accumulator.firstEvidence().isBlank())
                .map(DetectionAccumulator::toDetectedSkill)
                .toList();
    }

    private List<SkillCatalogEntry> loadEntries(ObjectMapper objectMapper) {
        ClassPathResource resource = new ClassPathResource("config/skill-catalog.json");
        try (InputStream inputStream = resource.getInputStream()) {
            return objectMapper.readValue(inputStream, new TypeReference<>() {
            });
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to load skill catalog", exception);
        }
    }

    private List<String> splitChunk(String chunk) {
        String[] segments = chunk.split("(?<=[.;:])\\s+|\\s+[\\u2022\\-]\\s+");
        Set<String> values = new LinkedHashSet<>();
        for (String segment : segments) {
            String collapsedSegment = normalizeForMatching(segment);
            if (collapsedSegment != null) {
                values.add(collapsedSegment);
            }

            String[] fragments = segment.split("\\s*(?:[|\\u2022,;]|/|\\s+et\\s+|\\s+and\\s+)\\s*");
            for (String fragment : fragments) {
                String normalized = normalizeForMatching(fragment);
                if (normalized != null) {
                    values.add(normalized);
                }
            }
        }
        return new ArrayList<>(values);
    }

    private String normalizeForMatching(String value) {
        String normalized = SkillTextSupport.normalizePlainText(value);
        if (normalized == null) {
            return null;
        }

        normalized = LEADING_DECORATION_PATTERN.matcher(normalized).replaceFirst("").trim();
        normalized = TRAILING_DECORATION_PATTERN.matcher(normalized).replaceFirst("").trim();

        if (normalized.isBlank() || URL_OR_HANDLE_PATTERN.matcher(normalized).find()) {
            return null;
        }

        return normalized;
    }

    private String toEvidenceExcerpt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.length() > 180 ? value.substring(0, 180).trim() : value;
    }

    private String toSearchKey(String value) {
        if (value == null) {
            return null;
        }

        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("asp\\s*\\.\\s*net", " aspnet ")
                .replaceAll("node\\s*\\.\\s*js", " nodejs ")
                .replaceAll("c\\s*#", " csharp ")
                .replaceAll("\\.\\s*net", " dotnet ")
                .replace("+", " plus ")
                .replace("&", " and ")
                .replace("/", " ");

        normalized = normalized.replaceAll("[^a-z0-9# ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();

        if (normalized.isBlank()) {
            return null;
        }

        return normalized;
    }

    private record CatalogPattern(
            String canonicalName,
            List<String> searchKeys
    ) {
        private boolean matches(String textSearchKey) {
            String padded = " " + textSearchKey + " ";
            for (String aliasSearchKey : searchKeys) {
                if (padded.contains(" " + aliasSearchKey + " ")) {
                    return true;
                }
            }
            return false;
        }

        private int score(String evidenceSearchKey, String evidence) {
            int score = 0;

            if (searchKeys.contains(evidenceSearchKey)) {
                score += 5;
            }

            int wordCount = evidence.isBlank() ? 0 : evidence.trim().split("\\s+").length;
            if (evidence.length() <= 36) {
                score += 3;
            } else if (evidence.length() <= 90) {
                score += 2;
            } else if (evidence.length() <= 140) {
                score += 1;
            } else {
                score -= 2;
            }

            if (wordCount > 12) {
                score -= 1;
            }

            if (evidence.matches("(?i)^(developpeur|développeur|developer|ingenieur|ingénieur|engineer|consultant)\\b.*")) {
                score -= 1;
            }

            return score;
        }
    }

    private static final class DetectionAccumulator {

        private final String canonicalName;
        private final CvSkillCategory category;
        private String firstEvidence;
        private int evidenceScore;
        private int frequency;

        private DetectionAccumulator(String canonicalName, CvSkillCategory category, String firstEvidence, int evidenceScore) {
            this.canonicalName = canonicalName;
            this.category = category;
            this.firstEvidence = firstEvidence;
            this.evidenceScore = evidenceScore;
        }

        private void increment() {
            frequency++;
        }

        private String firstEvidence() {
            return firstEvidence;
        }

        private void considerEvidence(String candidateEvidence, int candidateScore) {
            if (firstEvidence == null || candidateScore > evidenceScore) {
                firstEvidence = candidateEvidence;
                evidenceScore = candidateScore;
            }
        }

        private DetectedSkill toDetectedSkill() {
            double confidence = Math.min(1.0d, frequency / 3.0d);
            return new DetectedSkill(
                    canonicalName,
                    canonicalName,
                    firstEvidence,
                    confidence,
                    frequency,
                    firstEvidence,
                    category,
                    CvSkillSourceSection.OTHER,
                    null,
                    "skill-catalog"
            );
        }
    }

    public record CatalogSkillMatch(
            String canonicalName,
            CvSkillCategory category
    ) {
    }
}

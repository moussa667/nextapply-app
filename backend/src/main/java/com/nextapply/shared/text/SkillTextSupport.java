package com.nextapply.shared.text;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class SkillTextSupport {

    private static final Pattern ASP_NET_CORE_PATTERN = Pattern.compile("(?i)\\basp\\s*\\.?\\s*net\\s*core\\b");
    private static final Pattern DOT_NET_PATTERN = Pattern.compile("(?i)(?<!\\w)(?:\\.\\s*net|dot\\s*net)(?!\\w)");
    private static final Pattern POSTGRES_PATTERN = Pattern.compile("(?i)\\bpostgres(?:ql)?\\b");
    private static final Pattern SPRING_BOOT_PATTERN = Pattern.compile("(?i)\\bspring\\s*boot\\b|(?i)\\bspringboot\\b");
    private static final Pattern MULTIPLE_SPACES = Pattern.compile("\\s+");
    private static final Pattern TOO_MANY_BLANK_LINES = Pattern.compile("\\n{3,}");
    private static final Pattern INVISIBLE_FORMATTING_PATTERN = Pattern.compile("[\\u00AD\\u200B\\u200C\\u200D\\u2060\\uFEFF]");

    private SkillTextSupport() {
    }

    public static List<String> normalizeSkillList(List<String> rawSkills, int maxCount) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return List.of();
        }

        Map<String, String> deduplicated = new LinkedHashMap<>();
        for (String rawSkill : rawSkills) {
            String normalizedLabel = normalizeSkillLabel(rawSkill);
            if (normalizedLabel == null) {
                continue;
            }

            deduplicated.putIfAbsent(toMatchingKey(normalizedLabel), normalizedLabel);
        }

        if (deduplicated.size() > maxCount) {
            throw new IllegalArgumentException("Too many skills provided");
        }

        return List.copyOf(deduplicated.values());
    }

    public static String normalizeSkillLabel(String rawSkill) {
        String trimmed = trimToNull(sanitizeRawText(rawSkill));
        if (trimmed == null) {
            return null;
        }

        String normalizedText = normalizeTechnologyNamesInText(trimmed);
        String matchingKey = toMatchingKey(normalizedText);

        return switch (matchingKey) {
            case "dotnet" -> ".NET";
            case "aspnetcore" -> "ASP.NET Core";
            case "postgresql" -> "PostgreSQL";
            case "springboot" -> "Spring Boot";
            default -> collapseWhitespace(normalizedText);
        };
    }

    public static String normalizePlainText(String rawValue) {
        String normalized = sanitizeRawText(rawValue);
        if (normalized == null) {
            return null;
        }
        normalized = normalizeTechnologyNamesInText(normalized);
        normalized = normalized.replaceAll("[ \t]+\n", "\n");
        normalized = TOO_MANY_BLANK_LINES.matcher(normalized).replaceAll("\n\n");
        return trimToNull(normalized);
    }

    public static boolean textContainsSkill(String text, String skill) {
        String normalizedText = collapseForContainment(text);
        String normalizedSkill = collapseForContainment(skill);
        return normalizedText.contains(normalizedSkill);
    }

    public static boolean skillsLooselyMatch(String leftSkill, String rightSkill) {
        String normalizedLeft = normalizeSkillLabel(leftSkill);
        String normalizedRight = normalizeSkillLabel(rightSkill);
        if (normalizedLeft == null || normalizedRight == null) {
            return false;
        }

        if (toMatchingKey(normalizedLeft).equals(toMatchingKey(normalizedRight))) {
            return true;
        }

        List<String> leftTokens = tokenizeSkillPhrase(normalizedLeft);
        List<String> rightTokens = tokenizeSkillPhrase(normalizedRight);
        if (leftTokens.isEmpty() || rightTokens.isEmpty()) {
            return false;
        }

        return containsTokenSequence(leftTokens, rightTokens) || containsTokenSequence(rightTokens, leftTokens);
    }

    public static String toMatchingKey(String rawValue) {
        String normalized = collapseWhitespace(rawValue).toLowerCase(Locale.ROOT);
        String compact = normalized.replace(" ", "");

        if (compact.matches("(?:\\.net|dotnet)")) {
            return "dotnet";
        }

        if (compact.matches("asp\\.?netcore")) {
            return "aspnetcore";
        }

        if (compact.matches("postgres(?:ql)?")) {
            return "postgresql";
        }

        if (compact.matches("springboot")) {
            return "springboot";
        }

        return normalized;
    }

    public static List<String> intersectSkills(List<String> relevantSkills, List<String> requiredSkills) {
        if (relevantSkills == null || relevantSkills.isEmpty() || requiredSkills == null || requiredSkills.isEmpty()) {
            return List.of();
        }

        Map<String, String> requiredByKey = new LinkedHashMap<>();
        for (String skill : requiredSkills) {
            String normalized = normalizeSkillLabel(skill);
            if (normalized != null) {
                requiredByKey.putIfAbsent(toMatchingKey(normalized), normalized);
            }
        }

        List<String> matches = new ArrayList<>();
        for (String skill : relevantSkills) {
            String normalized = normalizeSkillLabel(skill);
            if (normalized != null && requiredByKey.containsKey(toMatchingKey(normalized))) {
                matches.add(normalized);
            }
        }

        return List.copyOf(matches);
    }

    private static String normalizeTechnologyNamesInText(String value) {
        String normalized = ASP_NET_CORE_PATTERN.matcher(value).replaceAll("ASP.NET Core");
        normalized = DOT_NET_PATTERN.matcher(normalized).replaceAll(".NET");
        normalized = POSTGRES_PATTERN.matcher(normalized).replaceAll("PostgreSQL");
        normalized = SPRING_BOOT_PATTERN.matcher(normalized).replaceAll("Spring Boot");
        return normalized;
    }

    private static String collapseWhitespace(String value) {
        return MULTIPLE_SPACES.matcher(value.trim()).replaceAll(" ");
    }

    private static String collapseForContainment(String value) {
        String normalized = normalizeTechnologyNamesInText(defaultString(value))
                .replace('\n', ' ')
                .replace('\t', ' ');
        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFKC);
        normalized = collapseWhitespace(normalized).toLowerCase(Locale.ROOT);
        return normalized;
    }

    private static List<String> tokenizeSkillPhrase(String value) {
        String normalized = normalizeTechnologyNamesInText(defaultString(value))
                .replace('\n', ' ')
                .replace('\t', ' ')
                .replace('#', ' ')
                .replace('+', ' ')
                .replace('&', ' ');
        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ");
        normalized = collapseWhitespace(normalized);
        if (normalized.isBlank()) {
            return List.of();
        }

        List<String> tokens = new ArrayList<>();
        for (String token : normalized.split(" ")) {
            if (!token.isBlank()) {
                tokens.add(token);
            }
        }
        return List.copyOf(tokens);
    }

    private static boolean containsTokenSequence(List<String> longer, List<String> shorter) {
        if (shorter.size() > longer.size()) {
            return false;
        }
        if (shorter.size() == 1 && shorter.getFirst().length() < 3) {
            return false;
        }

        for (int index = 0; index <= longer.size() - shorter.size(); index++) {
            boolean allMatch = true;
            for (int offset = 0; offset < shorter.size(); offset++) {
                if (!longer.get(index + offset).equals(shorter.get(offset))) {
                    allMatch = false;
                    break;
                }
            }
            if (allMatch) {
                return true;
            }
        }

        return false;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    private static String sanitizeRawText(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replace('\u2007', ' ');
        return INVISIBLE_FORMATTING_PATTERN.matcher(normalized).replaceAll("");
    }
}

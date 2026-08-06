package com.nextapply.applications.service.template;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MessageTemplateTextSupport {

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9]+)\\s*}}");
    private static final Pattern SPACE_BEFORE_PUNCTUATION = Pattern.compile("\\s+([,;:!?])");
    private static final Pattern SPACE_BEFORE_SENTENCE_PERIOD = Pattern.compile("\\s+\\.(?=\\s|$)");
    private static final Pattern TOO_MANY_BLANK_LINES = Pattern.compile("\\n{3,}");

    private MessageTemplateTextSupport() {
    }

    public static String render(String template, Map<String, String> variables) {
        String normalizedTemplate = normalizeTemplateSource(template);
        if (normalizedTemplate == null || normalizedTemplate.isBlank()) {
            return null;
        }

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(normalizedTemplate);
        StringBuffer buffer = new StringBuffer();

        while (matcher.find()) {
            String replacement = sanitizeInlineValue(variables.get(matcher.group(1)));
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
        }

        matcher.appendTail(buffer);
        return cleanupResolvedText(buffer.toString());
    }

    public static String sanitizeSnapshot(String value) {
        return render(value, Map.of());
    }

    public static String normalizeTemplateSource(String value) {
        if (value == null) {
            return null;
        }

        return value
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\r", "\n")
                .replace("\\t", "\t");
    }

    private static String cleanupResolvedText(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value
                .replace("\u00A0", " ")
                .replaceAll("[ \t]+\n", "\n");

        normalized = SPACE_BEFORE_PUNCTUATION.matcher(normalized).replaceAll("$1");
        normalized = SPACE_BEFORE_SENTENCE_PERIOD.matcher(normalized).replaceAll(".");
        normalized = TOO_MANY_BLANK_LINES.matcher(normalized).replaceAll("\n\n");

        String[] lines = normalized.split("\n", -1);
        StringBuilder builder = new StringBuilder();
        for (int index = 0; index < lines.length; index++) {
            if (index > 0) {
                builder.append('\n');
            }
            builder.append(stripTrailingWhitespace(lines[index]));
        }

        String cleaned = builder.toString().trim();
        return cleaned.isBlank() ? null : cleaned;
    }

    private static String sanitizeInlineValue(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        return value.trim();
    }

    private static String stripTrailingWhitespace(String value) {
        int end = value.length();
        while (end > 0 && Character.isWhitespace(value.charAt(end - 1))) {
            end--;
        }
        return value.substring(0, end);
    }
}

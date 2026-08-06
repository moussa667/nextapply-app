package com.nextapply.profile.service.analysis;

import com.nextapply.profile.enums.CvSkillSourceSection;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class SkillEvidenceValidator {

    private static final Pattern URL_OR_EMAIL_PATTERN = Pattern.compile(
            "(?i)(?:https?://|www\\.|linkedin\\.com|github\\.com/|gitlab\\.com/|\\b\\S+@\\S+\\b)"
    );
    private static final Pattern DATE_LINE_PATTERN = Pattern.compile(
            "(?i).*(?:\\b(?:janv|fev|fév|mars|avr|mai|juin|juil|aout|août|sept|oct|nov|dec|déc|january|february|march|april|may|june|july|august|september|october|november|december)\\b|\\b\\d{4}\\b).*"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(".*\\+?\\d(?:[\\d .-]{5,}\\d).*");
    private static final Pattern PURE_DECORATION_PATTERN = Pattern.compile("^[\\p{Punct}\\s]+$");
    private static final Set<String> REJECTED_HEADS = Set.of(
            "developpeur",
            "développeur",
            "developer",
            "ingenieur",
            "ingénieur",
            "engineer",
            "consultant",
            "stage",
            "stagiaire",
            "intern",
            "mission",
            "company",
            "entreprise"
    );

    public boolean isAcceptedSkillName(String rawName, CvSkillSourceSection sourceSection) {
        String normalized = normalize(rawName);
        if (normalized == null) {
            return false;
        }

        if (URL_OR_EMAIL_PATTERN.matcher(normalized).find()
                || DATE_LINE_PATTERN.matcher(normalized).matches()
                || PHONE_PATTERN.matcher(normalized).matches()
                || PURE_DECORATION_PATTERN.matcher(normalized).matches()) {
            return false;
        }

        int wordCount = normalized.split("\\s+").length;
        if (normalized.length() > 80 || wordCount > maxWordCount(sourceSection)) {
            return false;
        }

        String firstToken = normalizeKey(normalized).split(" ")[0];
        if (REJECTED_HEADS.contains(firstToken) && wordCount > 2) {
            return false;
        }

        return true;
    }

    public String normalizeEvidence(String evidence) {
        String normalized = normalize(evidence);
        if (normalized == null) {
            return null;
        }

        if (URL_OR_EMAIL_PATTERN.matcher(normalized).find() || PHONE_PATTERN.matcher(normalized).matches()) {
            return null;
        }

        return normalized.length() > 220 ? normalized.substring(0, 220).trim() : normalized;
    }

    public String normalizeSkillName(String rawName) {
        return normalize(rawName);
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }

        String normalized = value
                .replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .replaceFirst("^[\\u2022\\-–—|,;:/()\\[\\]]+\\s*", "")
                .replaceFirst("\\s*[\\u2022\\-–—|,;:/()\\[\\]]+$", "")
                .trim();

        return normalized.isBlank() ? null : normalized;
    }

    public String normalizeKey(String value) {
        return Normalizer.normalize(defaultString(value), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9#+/. ]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private int maxWordCount(CvSkillSourceSection sourceSection) {
        return switch (sourceSection == null ? CvSkillSourceSection.OTHER : sourceSection) {
            case SKILLS, LANGUAGES, CERTIFICATIONS, HEADER -> 6;
            default -> 8;
        };
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }
}

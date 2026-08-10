package com.nextapply.applications.enums;

import java.util.Locale;

public enum ApplicationChannel {
    DIRECT_EMAIL("Email direct"),
    LINKEDIN_DIRECT_MESSAGE("Message prive LinkedIn"),
    COMPANY_WEBSITE("Site entreprise"),
    LINKEDIN_EASY_APPLY("LinkedIn Easy Apply"),
    WELCOME_TO_THE_JUNGLE("Welcome to the Jungle"),
    JOB_BOARD("Job board"),
    REFERRAL("Cooptation"),
    RECRUITER_OUTREACH("Prise de contact recruteur"),
    OTHER("Autre"),
    UNKNOWN("Inconnu");

    private final String label;

    ApplicationChannel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isPortalLike() {
        return this == COMPANY_WEBSITE
                || this == WELCOME_TO_THE_JUNGLE
                || this == JOB_BOARD;
    }

    public static ApplicationChannel fromLegacyValue(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }

        String normalized = rawValue.trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');

        return switch (normalized) {
            case "EMAIL_DIRECT", "DIRECT_EMAIL" -> DIRECT_EMAIL;
            case "LINKEDIN_DIRECT_MESSAGE", "LINKEDIN_DM", "LINKEDIN_MESSAGE", "MESSAGE_LINKEDIN" ->
                    LINKEDIN_DIRECT_MESSAGE;
            case "SITE_ENTREPRISE", "COMPANY_WEBSITE", "SITE_CARRIERE", "COMPANY_SITE" -> COMPANY_WEBSITE;
            case "LINKEDIN", "LINKEDIN_EASY_APPLY", "EASY_APPLY" -> LINKEDIN_EASY_APPLY;
            case "WELCOME_TO_THE_JUNGLE", "WTTJ" -> WELCOME_TO_THE_JUNGLE;
            case "JOB_BOARD", "JOBBOARD", "INDEED", "MONSTER", "APEC" -> JOB_BOARD;
            case "COOPTATION", "REFERRAL", "REFERAL" -> REFERRAL;
            case "RECRUITER_OUTREACH", "OUTREACH_RECRUTEUR", "RECRUTEUR" -> RECRUITER_OUTREACH;
            case "AUTRE", "OTHER" -> OTHER;
            default -> UNKNOWN;
        };
    }
}

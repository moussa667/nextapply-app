package com.nextapply.applications.enums;

import java.util.Locale;

public enum ApplicationCompanyType {
    STARTUP("Startup"),
    PME("PME"),
    ESN("ESN"),
    RECRUITMENT_AGENCY("Recruitment agency"),
    BANK_INSURANCE("Bank / Insurance"),
    LARGE_COMPANY("Large company"),
    OTHER("Other");

    private final String label;

    ApplicationCompanyType(String label) {
        this.label = label;
    }

    public static ApplicationCompanyType fromStoredValue(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return null;
        }

        String normalized = rawValue.trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');

        return switch (normalized) {
            case "STARTUP" -> STARTUP;
            case "PME" -> PME;
            case "ESN" -> ESN;
            case "RECRUITMENT_AGENCY", "CABINET_RECRUTEMENT" -> RECRUITMENT_AGENCY;
            // "BANK" is the legacy stored value from before the BANK_INSURANCE rename (Sprint 7.7).
            case "BANK", "BANK_INSURANCE" -> BANK_INSURANCE;
            case "LARGE_COMPANY", "SCALE_UP", "SCALEUP", "GRAND_GROUPE", "GRANDGROUPE" -> LARGE_COMPANY;
            case "OTHER", "AUTRE", "CABINET", "REMOTE_FIRST" -> OTHER;
            default -> OTHER;
        };
    }

    public String label() {
        return label;
    }
}

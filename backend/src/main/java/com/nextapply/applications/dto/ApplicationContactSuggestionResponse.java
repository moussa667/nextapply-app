package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationContactType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ApplicationContactSuggestionResponse(
        UUID contactId,
        UUID sourceApplicationId,
        String fullName,
        String email,
        String linkedinUrl,
        String city,
        String roleOrTitle,
        ApplicationContactType contactType,
        String notes,
        boolean primaryContact,
        String sourceJobTitle,
        String sourceApplicationLocation,
        LocalDate sourceApplicationDate,
        int usageCount,
        boolean sameCityAsCurrentApplication,
        Instant lastUsedAt
) {
}

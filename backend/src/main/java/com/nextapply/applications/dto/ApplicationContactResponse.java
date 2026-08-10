package com.nextapply.applications.dto;

import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationContactChannel;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import com.nextapply.applications.enums.ApplicationContactType;
import java.time.Instant;
import java.util.UUID;

public record ApplicationContactResponse(
        UUID id,
        UUID applicationId,
        String fullName,
        String email,
        String linkedinUrl,
        String phone,
        String city,
        String roleOrTitle,
        ApplicationContactType contactType,
        ApplicationContactChannel channel,
        ApplicationContactConnectionStatus connectionStatus,
        Instant connectionRequestedAt,
        Instant connectedAt,
        String notes,
        boolean primaryContact,
        Instant createdAt,
        Instant updatedAt
) {

    public static ApplicationContactResponse from(ApplicationContact contact) {
        return new ApplicationContactResponse(
                contact.getId(),
                contact.getApplication().getId(),
                contact.getFullName(),
                contact.getEmail(),
                contact.getLinkedinUrl(),
                contact.getPhone(),
                contact.getCity(),
                contact.getRoleOrTitle(),
                contact.getContactType(),
                contact.getChannel(),
                contact.getConnectionStatus(),
                contact.getConnectionRequestedAt(),
                contact.getConnectedAt(),
                contact.getNotes(),
                contact.isPrimaryContact(),
                contact.getCreatedAt(),
                contact.getUpdatedAt()
        );
    }
}

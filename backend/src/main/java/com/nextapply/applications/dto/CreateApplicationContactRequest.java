package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.ApplicationContactChannel;
import com.nextapply.applications.enums.ApplicationContactConnectionStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateApplicationContactRequest(
        @NotBlank
        @Size(max = 150)
        String fullName,

        @Email
        @Size(max = 255)
        String email,

        @Size(max = 2048)
        String linkedinUrl,

        @Size(max = 50)
        String phone,

        @Size(max = 120)
        String city,

        @Size(max = 150)
        String roleOrTitle,

        @NotNull
        ApplicationContactType contactType,

        ApplicationContactChannel channel,

        ApplicationContactConnectionStatus connectionStatus,

        @Size(max = 5000)
        String notes,

        boolean primaryContact
) {
}

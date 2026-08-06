package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationContactType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateApplicationContactRequest(
        @NotBlank
        @Size(max = 150)
        String fullName,

        @Email
        @Size(max = 255)
        String email,

        @Size(max = 2048)
        String linkedinUrl,

        @Size(max = 120)
        String city,

        @Size(max = 150)
        String roleOrTitle,

        @NotNull
        ApplicationContactType contactType,

        @Size(max = 5000)
        String notes,

        boolean primaryContact
) {
}

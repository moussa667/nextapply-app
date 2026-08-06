package com.nextapply.users.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateCurrentUserRequest(
        @NotBlank
        @Size(max = 100)
        String firstName,

        @NotBlank
        @Size(max = 100)
        String lastName,

        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @Size(max = 20)
        List<@NotBlank @Size(max = 80) String> mainSkills,

        @Size(max = 150)
        String professionalTitle,

        @Size(max = 500)
        String professionalSummary
) {
}

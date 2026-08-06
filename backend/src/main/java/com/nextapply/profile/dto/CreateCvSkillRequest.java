package com.nextapply.profile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCvSkillRequest(
        @NotBlank
        @Size(max = 100)
        String displayName
) {
}

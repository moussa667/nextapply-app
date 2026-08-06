package com.nextapply.profile.dto;

import jakarta.validation.constraints.Size;

public record UpdateCvSkillRequest(
        @Size(max = 100)
        String displayName,
        Boolean verified
) {
}

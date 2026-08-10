package com.nextapply.applications.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AnalyzeJobOfferRequest(
        @NotNull
        UUID cvId,
        @Size(max = 20000)
        String jobDescription,
        @Size(max = 4)
        List<String> selectedSkills
) {
}

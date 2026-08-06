package com.nextapply.applications.dto;

import java.util.List;

public record ApplicationActionPlanResponse(
        List<ApplicationActionResponse> actions,
        ApplicationRecommendationResponse recommendation
) {
}

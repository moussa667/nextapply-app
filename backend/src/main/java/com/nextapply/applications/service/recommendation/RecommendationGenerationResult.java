package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.ApplicationAction;

record RecommendationGenerationResult(
        ApplicationAction action,
        boolean blocked,
        String blockingReason,
        String reasoningSummary
) {

    static RecommendationGenerationResult blocked(String blockingReason) {
        return new RecommendationGenerationResult(null, true, blockingReason, null);
    }

    static RecommendationGenerationResult none(String reasoningSummary) {
        return new RecommendationGenerationResult(null, false, null, reasoningSummary);
    }

    static RecommendationGenerationResult action(ApplicationAction action) {
        return new RecommendationGenerationResult(action, false, null, action.getReasoningSummary());
    }
}

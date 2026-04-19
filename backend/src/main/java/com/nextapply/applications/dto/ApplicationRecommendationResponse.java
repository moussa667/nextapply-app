package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.LocalDate;

public record ApplicationRecommendationResponse(
        ApplicationActionType recommendedActionType,
        LocalDate recommendedFor,
        ApplicationActionChannel channel,
        String reasoningSummary,
        boolean blocked,
        String blockingReason
) {

    public static ApplicationRecommendationResponse blocked(String blockingReason) {
        return new ApplicationRecommendationResponse(null, null, null, null, true, blockingReason);
    }

    public static ApplicationRecommendationResponse none(String reasoningSummary) {
        return new ApplicationRecommendationResponse(null, null, null, reasoningSummary, false, null);
    }
}

package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.enums.RecommendationTargetType;
import com.nextapply.applications.enums.SuggestedMessageApproach;
import java.time.LocalDate;
import java.util.List;

public record ApplicationRecommendationResponse(
        RecommendationKind recommendationKind,
        ApplicationActionType recommendedActionType,
        LocalDate recommendedFor,
        ApplicationActionChannel channel,
        FollowUpFeasibility followUpFeasibility,
        String reasoningKey,
        boolean blocked,
        String blockingReasonKey,
        String guidanceTitleKey,
        List<String> guidanceStepKeys,
        RecommendationTargetType suggestedTargetType,
        SuggestedMessageApproach suggestedMessageApproach
) {

    public static ApplicationRecommendationResponse blocked(
            String blockingReasonKey,
            FollowUpFeasibility followUpFeasibility,
            String guidanceTitleKey,
            List<String> guidanceStepKeys
    ) {
        return new ApplicationRecommendationResponse(
                RecommendationKind.NO_ACTION,
                null,
                null,
                null,
                followUpFeasibility,
                null,
                true,
                blockingReasonKey,
                guidanceTitleKey,
                guidanceStepKeys,
                null,
                SuggestedMessageApproach.WAIT_AND_MONITOR
        );
    }

    public static ApplicationRecommendationResponse none(
            String reasoningKey,
            FollowUpFeasibility followUpFeasibility,
            String guidanceTitleKey,
            List<String> guidanceStepKeys
    ) {
        return new ApplicationRecommendationResponse(
                RecommendationKind.NO_ACTION,
                null,
                null,
                null,
                followUpFeasibility,
                reasoningKey,
                false,
                null,
                guidanceTitleKey,
                guidanceStepKeys,
                null,
                SuggestedMessageApproach.WAIT_AND_MONITOR
        );
    }
}

package com.nextapply.applications.dto;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.enums.FollowUpFeasibility;
import com.nextapply.applications.enums.RecommendationKind;
import com.nextapply.applications.enums.RecommendationTargetType;
import com.nextapply.applications.enums.SuggestedMessageApproach;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ApplicationRecommendationResponse(
        RecommendationKind recommendationKind,
        ApplicationActionType recommendedActionType,
        LocalDate recommendedFor,
        LocalDate recommendedFrom,
        LocalDate targetDate,
        LocalDate recommendedUntil,
        ApplicationActionChannel channel,
        FollowUpFeasibility followUpFeasibility,
        String reasoningKey,
        String explanation,
        boolean blocked,
        String blockingReasonKey,
        String guidanceTitleKey,
        List<String> guidanceStepKeys,
        RecommendationTargetType suggestedTargetType,
        SuggestedMessageApproach suggestedMessageApproach,
        ApplicationActionTimingStatus timingStatus,
        boolean availableNow,
        boolean canPrepareMessage,
        UUID targetContactId,
        String targetContactName,
        String schedulingPolicyVersion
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
                null,
                null,
                null,
                followUpFeasibility,
                null,
                null,
                true,
                blockingReasonKey,
                guidanceTitleKey,
                guidanceStepKeys,
                null,
                SuggestedMessageApproach.WAIT_AND_MONITOR,
                ApplicationActionTimingStatus.BLOCKED,
                false,
                false,
                null,
                null,
                null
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
                null,
                null,
                null,
                followUpFeasibility,
                reasoningKey,
                null,
                false,
                null,
                guidanceTitleKey,
                guidanceStepKeys,
                null,
                SuggestedMessageApproach.WAIT_AND_MONITOR,
                null,
                false,
                false,
                null,
                null,
                null
        );
    }
}

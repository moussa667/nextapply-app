package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionType;
import java.time.LocalDate;

public record ActionRecommendationCandidate(
        ApplicationActionType actionType,
        LocalDate recommendedFor,
        ApplicationActionChannel channel,
        ApplicationContact targetContact,
        String reasoningSummary
) {
}

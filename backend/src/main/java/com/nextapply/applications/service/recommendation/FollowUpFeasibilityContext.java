package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.FollowUpFeasibility;
import java.util.List;

public record FollowUpFeasibilityContext(
        ApplicationChannel applicationChannel,
        FollowUpFeasibility followUpFeasibility,
        boolean hasStoredContacts,
        boolean hasAnyDirectContactSignal,
        boolean hasKnownRecruiterEmail,
        boolean hasKnownRecruiterLinkedin,
        boolean hasEmailContact,
        boolean hasLinkedinContact,
        boolean hasReachableLinkedinContact,
        boolean hasPendingLinkedinConnection,
        ApplicationContact formalFollowUpContact,
        ApplicationContact nudgeContact,
        ApplicationContact connectionRequestContact,
        List<ApplicationContact> contacts
) {

    public boolean directFormalFollowUpPossible() {
        return followUpFeasibility == FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE;
    }

    public boolean shouldFindContactFirst() {
        return !directFormalFollowUpPossible()
                && nudgeContact == null
                && connectionRequestContact == null
                && !hasPendingLinkedinConnection;
    }
}

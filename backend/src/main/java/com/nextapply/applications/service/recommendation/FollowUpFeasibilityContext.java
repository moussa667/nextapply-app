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
        ApplicationContact formalFollowUpContact,
        ApplicationContact nudgeContact,
        List<ApplicationContact> contacts
) {

    public boolean directFormalFollowUpPossible() {
        return followUpFeasibility == FollowUpFeasibility.DIRECT_FOLLOW_UP_POSSIBLE;
    }

    public boolean shouldFindContactFirst() {
        return !directFormalFollowUpPossible() && nudgeContact == null;
    }
}

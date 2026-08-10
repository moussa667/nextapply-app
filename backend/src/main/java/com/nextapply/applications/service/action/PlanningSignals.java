package com.nextapply.applications.service.action;

import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import java.time.LocalDate;

public record PlanningSignals(
        ApplicationProcessSpeed processSpeed,
        ApplicationChannel applicationChannel,
        boolean portalLike,
        boolean directEmailPossible,
        boolean linkedinPossible,
        boolean linkedinConnectionPossible,
        boolean explicitContactInvitation,
        boolean explicitVerySlow,
        LocalDate currentWorkingDate,
        LocalDate contactAllowedFrom,
        LocalDate formalAllowedFrom,
        LocalDate portalReviewFrom
) {
}

package com.nextapply.applications.service.action;

import com.nextapply.applications.entity.ApplicationAction;
import com.nextapply.applications.enums.ApplicationActionTimingStatus;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

@Service
public class ActionTimingStatusResolver {

    public ApplicationActionTimingStatus resolve(ApplicationAction action, LocalDate today) {
        if (action == null) {
            return ApplicationActionTimingStatus.UPCOMING;
        }

        return action.resolveTimingStatus(today);
    }

    public boolean isToday(ApplicationAction action, LocalDate today) {
        ApplicationActionTimingStatus timingStatus = resolve(action, today);
        return timingStatus == ApplicationActionTimingStatus.DUE_TODAY;
    }

    public boolean isOverdue(ApplicationAction action, LocalDate today) {
        return resolve(action, today) == ApplicationActionTimingStatus.OVERDUE;
    }
}

package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.entity.ApplicationContact;
import com.nextapply.applications.enums.ApplicationContactType;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.service.action.PlanningWindow;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NudgeSchedulingPolicy {

    private final WorkingDayService workingDayService;

    public PlanningWindow connectionRequestWindow(
            ApplicationProcessSpeed processSpeed,
            LocalDate earliestAllowedFrom,
            LocalDate contactAvailableFrom,
            boolean explicitContactInvitation,
            LocalDate currentDate
    ) {
        LocalDate start = normalize(maxDate(earliestAllowedFrom, contactAvailableFrom, currentDate));
        int offset = explicitContactInvitation
                ? 0
                : switch (normalizeSpeed(processSpeed)) {
                    case FAST -> 1;
                    case STANDARD, UNKNOWN -> 2;
                    case SLOW -> 3;
                };
        LocalDate target = workingDayService.addWorkingDays(start, offset);
        LocalDate end = workingDayService.addWorkingDays(target, 2);
        return new PlanningWindow(start, target, end);
    }

    public PlanningWindow nudgeWindow(
            ApplicationProcessSpeed processSpeed,
            LocalDate earliestAllowedFrom,
            LocalDate contactReachableFrom,
            boolean explicitContactInvitation,
            ApplicationContact targetContact,
            LocalDate currentDate
    ) {
        LocalDate start = normalize(maxDate(earliestAllowedFrom, contactReachableFrom, currentDate));
        int offset = resolveNudgeOffset(processSpeed, explicitContactInvitation, targetContact);
        LocalDate target = workingDayService.addWorkingDays(start, offset);
        LocalDate end = workingDayService.addWorkingDays(target, 1);
        LocalDate recommendedFrom = explicitContactInvitation ? start : target;
        return new PlanningWindow(recommendedFrom, target, end);
    }

    private ApplicationProcessSpeed normalizeSpeed(ApplicationProcessSpeed processSpeed) {
        return processSpeed == null ? ApplicationProcessSpeed.UNKNOWN : processSpeed;
    }

    private LocalDate normalize(LocalDate date) {
        return workingDayService.nextWorkingDayOnOrAfter(date);
    }

    private int resolveNudgeOffset(
            ApplicationProcessSpeed processSpeed,
            boolean explicitContactInvitation,
            ApplicationContact targetContact
    ) {
        if (explicitContactInvitation) {
            return 0;
        }

        ApplicationContactType contactType = targetContact == null ? ApplicationContactType.OTHER : targetContact.getContactType();
        ApplicationProcessSpeed normalizedSpeed = normalizeSpeed(processSpeed);

        return switch (contactType) {
            case RECRUITER, HR -> normalizedSpeed == ApplicationProcessSpeed.FAST ? 1 : 1;
            case HIRING_MANAGER -> normalizedSpeed == ApplicationProcessSpeed.FAST ? 1 : 2;
            case REFERRER -> normalizedSpeed == ApplicationProcessSpeed.FAST ? 0 : 1;
            case OTHER -> normalizedSpeed == ApplicationProcessSpeed.FAST ? 1 : 2;
        };
    }

    private LocalDate maxDate(LocalDate... dates) {
        LocalDate candidate = null;
        for (LocalDate date : dates) {
            if (date == null) {
                continue;
            }
            candidate = candidate == null || date.isAfter(candidate) ? date : candidate;
        }
        return candidate;
    }
}

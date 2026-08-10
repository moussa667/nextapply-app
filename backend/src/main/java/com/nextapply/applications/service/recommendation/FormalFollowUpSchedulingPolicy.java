package com.nextapply.applications.service.recommendation;

import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.service.action.PlanningWindow;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
    @RequiredArgsConstructor
public class FormalFollowUpSchedulingPolicy {

    private final WorkingDayService workingDayService;

    public PlanningWindow followUp1Window(
            ApplicationProcessSpeed processSpeed,
            ApplicationChannel applicationChannel,
            LocalDate anchorDate,
            boolean explicitVerySlow
    ) {
        LocalDate normalizedAnchor = normalize(anchorDate);
        if (explicitVerySlow) {
            return buildWindow(normalizedAnchor, 10, 11, 12);
        }

        if (applicationChannel == ApplicationChannel.DIRECT_EMAIL) {
            return buildWindow(normalizedAnchor, 5, 6, 7);
        }

        return switch (normalizeSpeed(processSpeed)) {
            case FAST -> buildWindow(normalizedAnchor, 6, 7, 8);
            case SLOW -> buildWindow(normalizedAnchor, 8, 9, 10);
            case STANDARD, UNKNOWN -> buildWindow(normalizedAnchor, 7, 8, 9);
        };
    }

    public PlanningWindow followUp2Window(LocalDate actualFollowUp1Date) {
        LocalDate normalizedAnchor = normalize(actualFollowUp1Date);
        return buildWindow(normalizedAnchor, 5, 6, 7);
    }

    public PlanningWindow portalReviewWindow(ApplicationProcessSpeed processSpeed, LocalDate earliestAllowedFrom) {
        LocalDate start = normalize(earliestAllowedFrom);
        LocalDate target = workingDayService.addWorkingDays(start, switch (normalizeSpeed(processSpeed)) {
            case FAST -> 2;
            case STANDARD, UNKNOWN -> 4;
            case SLOW -> 6;
        });
        LocalDate end = workingDayService.addWorkingDays(target, 3);
        return new PlanningWindow(start, target, end);
    }

    private ApplicationProcessSpeed normalizeSpeed(ApplicationProcessSpeed processSpeed) {
        return processSpeed == null ? ApplicationProcessSpeed.UNKNOWN : processSpeed;
    }

    public PlanningWindow shiftWindowOnOrAfter(PlanningWindow window, LocalDate floorDate) {
        LocalDate normalizedFloorDate = normalize(floorDate);
        if (window.recommendedFrom() == null
                || window.targetDate() == null
                || window.recommendedUntil() == null
                || !normalizedFloorDate.isAfter(window.recommendedFrom())) {
            return window;
        }

        int startOffset = workingDayDistance(window.recommendedFrom(), window.targetDate());
        int endOffset = workingDayDistance(window.targetDate(), window.recommendedUntil());
        LocalDate shiftedFromDate = normalizedFloorDate;
        LocalDate shiftedTargetDate = workingDayService.addWorkingDays(shiftedFromDate, startOffset);
        LocalDate shiftedUntilDate = workingDayService.addWorkingDays(shiftedTargetDate, endOffset);
        return new PlanningWindow(shiftedFromDate, shiftedTargetDate, shiftedUntilDate);
    }

    private LocalDate normalize(LocalDate date) {
        return workingDayService.nextWorkingDayOnOrAfter(date);
    }

    private PlanningWindow buildWindow(LocalDate anchorDate, int fromOffset, int targetOffset, int untilOffset) {
        return new PlanningWindow(
                workingDayService.addWorkingDays(anchorDate, fromOffset),
                workingDayService.addWorkingDays(anchorDate, targetOffset),
                workingDayService.addWorkingDays(anchorDate, untilOffset)
        );
    }

    private int workingDayDistance(LocalDate start, LocalDate end) {
        if (start == null || end == null || !end.isAfter(start)) {
            return 0;
        }

        int distance = 0;
        LocalDate cursor = start;
        while (cursor.isBefore(end)) {
            cursor = workingDayService.nextWorkingDay(cursor);
            distance++;
        }
        return distance;
    }
}

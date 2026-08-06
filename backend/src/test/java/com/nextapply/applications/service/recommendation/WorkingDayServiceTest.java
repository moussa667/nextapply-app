package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class WorkingDayServiceTest {

    private final WorkingDayService workingDayService = new WorkingDayService();

    @Test
    void weekendIsNotAWorkingDay() {
        assertFalse(workingDayService.isWorkingDay(LocalDate.of(2026, 5, 23)));
        assertFalse(workingDayService.isWorkingDay(LocalDate.of(2026, 5, 24)));
        assertTrue(workingDayService.isWorkingDay(LocalDate.of(2026, 5, 25)));
    }

    @Test
    void nextWorkingDayOnOrAfterSkipsWeekend() {
        assertEquals(
                LocalDate.of(2026, 5, 25),
                workingDayService.nextWorkingDayOnOrAfter(LocalDate.of(2026, 5, 23))
        );
    }

    @Test
    void addWorkingDaysSkipsSaturdayAndSunday() {
        assertEquals(
                LocalDate.of(2026, 5, 27),
                workingDayService.addWorkingDays(LocalDate.of(2026, 5, 21), 4)
        );
    }
}

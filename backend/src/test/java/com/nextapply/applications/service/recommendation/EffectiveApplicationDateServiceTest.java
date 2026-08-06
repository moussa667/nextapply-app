package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class EffectiveApplicationDateServiceTest {

    private final EffectiveApplicationDateService effectiveApplicationDateService =
            new EffectiveApplicationDateService(new WorkingDayService());

    @Test
    void beforeCutoffKeepsSameWorkingDay() {
        assertEquals(
                LocalDate.of(2026, 5, 21),
                effectiveApplicationDateService.calculateEffectiveDate(
                        LocalDate.of(2026, 5, 21),
                        LocalTime.of(16, 29)
                )
        );
    }

    @Test
    void atCutoffMovesToNextWorkingDay() {
        assertEquals(
                LocalDate.of(2026, 5, 22),
                effectiveApplicationDateService.calculateEffectiveDate(
                        LocalDate.of(2026, 5, 21),
                        LocalTime.of(16, 30)
                )
        );
    }

    @Test
    void fridayAfterCutoffMovesToMonday() {
        assertEquals(
                LocalDate.of(2026, 5, 25),
                effectiveApplicationDateService.calculateEffectiveDate(
                        LocalDate.of(2026, 5, 22),
                        LocalTime.of(18, 0)
                )
        );
    }

    @Test
    void weekendMovesToNextWorkingDay() {
        assertEquals(
                LocalDate.of(2026, 5, 25),
                effectiveApplicationDateService.calculateEffectiveDate(
                        LocalDate.of(2026, 5, 23),
                        LocalTime.of(11, 0)
                )
        );
    }
}

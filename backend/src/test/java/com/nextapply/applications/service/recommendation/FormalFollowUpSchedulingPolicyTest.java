package com.nextapply.applications.service.recommendation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nextapply.applications.enums.ApplicationChannel;
import com.nextapply.applications.enums.ApplicationProcessSpeed;
import com.nextapply.applications.service.action.PlanningWindow;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FormalFollowUpSchedulingPolicyTest {

    private final WorkingDayService workingDayService = new WorkingDayService();
    private final FormalFollowUpSchedulingPolicy policy = new FormalFollowUpSchedulingPolicy(workingDayService);

    @Test
    void followUp1DirectEmailUsesFiveToSevenWorkingDays() {
        PlanningWindow window = policy.followUp1Window(
                ApplicationProcessSpeed.FAST,
                ApplicationChannel.DIRECT_EMAIL,
                LocalDate.of(2026, 8, 7),
                false
        );

        assertEquals(LocalDate.of(2026, 8, 14), window.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 17), window.targetDate());
        assertEquals(LocalDate.of(2026, 8, 18), window.recommendedUntil());
    }

    @Test
    void followUp1FastWindowUsesSixToEightWorkingDays() {
        PlanningWindow window = policy.followUp1Window(
                ApplicationProcessSpeed.FAST,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 8, 7),
                false
        );

        assertEquals(LocalDate.of(2026, 8, 17), window.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 18), window.targetDate());
        assertEquals(LocalDate.of(2026, 8, 19), window.recommendedUntil());
    }

    @Test
    void followUp1StandardAndUnknownShareSevenToNineWorkingDayWindow() {
        PlanningWindow standardWindow = policy.followUp1Window(
                ApplicationProcessSpeed.STANDARD,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 8, 7),
                false
        );
        PlanningWindow unknownWindow = policy.followUp1Window(
                ApplicationProcessSpeed.UNKNOWN,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 8, 7),
                false
        );

        assertEquals(LocalDate.of(2026, 8, 18), standardWindow.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 19), standardWindow.targetDate());
        assertEquals(LocalDate.of(2026, 8, 20), standardWindow.recommendedUntil());
        assertEquals(standardWindow, unknownWindow);
    }

    @Test
    void followUp1SlowWindowUsesEightToTenWorkingDays() {
        PlanningWindow window = policy.followUp1Window(
                ApplicationProcessSpeed.SLOW,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 8, 7),
                false
        );

        assertEquals(LocalDate.of(2026, 8, 19), window.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 20), window.targetDate());
        assertEquals(LocalDate.of(2026, 8, 21), window.recommendedUntil());
    }

    @Test
    void followUp1ExplicitVerySlowUsesTenToTwelveWorkingDays() {
        PlanningWindow window = policy.followUp1Window(
                ApplicationProcessSpeed.FAST,
                ApplicationChannel.COMPANY_WEBSITE,
                LocalDate.of(2026, 8, 7),
                true
        );

        assertEquals(LocalDate.of(2026, 8, 21), window.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 24), window.targetDate());
        assertEquals(LocalDate.of(2026, 8, 25), window.recommendedUntil());
    }

    @Test
    void followUp2UsesFiveToSevenWorkingDaysAfterRealCompletionDate() {
        PlanningWindow window = policy.followUp2Window(LocalDate.of(2026, 8, 12));

        assertEquals(LocalDate.of(2026, 8, 19), window.recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 20), window.targetDate());
        assertEquals(LocalDate.of(2026, 8, 21), window.recommendedUntil());
    }
}

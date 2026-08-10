package com.nextapply.applications.service.action;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nextapply.applications.enums.ApplicationActionChannel;
import com.nextapply.applications.enums.ApplicationActionReminderMode;
import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.service.recommendation.WorkingDayService;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CollisionPolicyTest {

    private final CollisionPolicy collisionPolicy = new CollisionPolicy(new WorkingDayService());

    @Test
    void shiftsHumanContactActionWhenSameDayOrConsecutiveDayWouldCollide() {
        PlannedActionDraft sendNudge = draft(
                ApplicationActionType.SEND_NUDGE,
                LocalDate.of(2026, 8, 10),
                LocalDate.of(2026, 8, 10),
                LocalDate.of(2026, 8, 11),
                "DIRECT_NUDGE_AVAILABLE"
        );
        PlannedActionDraft followUp1 = draft(
                ApplicationActionType.FOLLOW_UP_1,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 12),
                "FORMAL_FOLLOW_UP_1"
        );

        List<PlannedActionDraft> resolved = collisionPolicy.resolve(List.of(followUp1, sendNudge));
        PlannedActionDraft shiftedFollowUp1 = resolved.stream()
                .filter(candidate -> candidate.actionType() == ApplicationActionType.FOLLOW_UP_1)
                .findFirst()
                .orElseThrow();

        assertEquals(LocalDate.of(2026, 8, 12), shiftedFollowUp1.window().recommendedFrom());
        assertEquals(LocalDate.of(2026, 8, 12), shiftedFollowUp1.window().targetDate());
        assertEquals(LocalDate.of(2026, 8, 13), shiftedFollowUp1.window().recommendedUntil());
        assertEquals("FORMAL_FOLLOW_UP_1_COLLISION_SHIFTED", shiftedFollowUp1.reasoningCode());
        assertTrue(shiftedFollowUp1.reasoningDetails().contains("Date moved to 2026-08-12"));
    }

    @Test
    void explicitOverrideBypassesCollisionShift() {
        PlannedActionDraft connectionRequest = draft(
                ApplicationActionType.SEND_CONNECTION_REQUEST,
                LocalDate.of(2026, 8, 10),
                LocalDate.of(2026, 8, 10),
                LocalDate.of(2026, 8, 12),
                "LINKEDIN_CONNECTION_FIRST"
        );
        PlannedActionDraft explicitNudge = draft(
                ApplicationActionType.SEND_NUDGE,
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 11),
                LocalDate.of(2026, 8, 12),
                "EXPLICIT_CONTACT_INVITATION_NUDGE"
        );

        List<PlannedActionDraft> resolved = collisionPolicy.resolve(List.of(connectionRequest, explicitNudge));
        PlannedActionDraft preservedExplicitNudge = resolved.stream()
                .filter(candidate -> candidate.actionType() == ApplicationActionType.SEND_NUDGE)
                .findFirst()
                .orElseThrow();

        assertEquals(LocalDate.of(2026, 8, 11), preservedExplicitNudge.window().targetDate());
        assertEquals("EXPLICIT_CONTACT_INVITATION_NUDGE", preservedExplicitNudge.reasoningCode());
    }

    private PlannedActionDraft draft(
            ApplicationActionType actionType,
            LocalDate recommendedFrom,
            LocalDate targetDate,
            LocalDate recommendedUntil,
            String reasoningCode
    ) {
        return new PlannedActionDraft(
                actionType,
                new PlanningWindow(recommendedFrom, targetDate, recommendedUntil),
                ApplicationActionChannel.EMAIL,
                ApplicationActionReminderMode.NORMAL,
                null,
                reasoningCode,
                "summary",
                "details",
                "adaptive-follow-up-v1",
                null
        );
    }
}

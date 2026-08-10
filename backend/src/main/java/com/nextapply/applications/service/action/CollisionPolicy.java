package com.nextapply.applications.service.action;

import com.nextapply.applications.enums.ApplicationActionType;
import com.nextapply.applications.service.recommendation.WorkingDayService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CollisionPolicy {

    private static final Set<ApplicationActionType> HUMAN_CONTACT_ACTIONS = EnumSet.of(
            ApplicationActionType.SEND_CONNECTION_REQUEST,
            ApplicationActionType.SEND_NUDGE,
            ApplicationActionType.NUDGE,
            ApplicationActionType.FOLLOW_UP_1,
            ApplicationActionType.FOLLOW_UP_2
    );

    private final WorkingDayService workingDayService;

    public List<PlannedActionDraft> resolve(List<PlannedActionDraft> drafts) {
        List<PlannedActionDraft> prioritizedDrafts = drafts.stream()
                .sorted(Comparator
                        .comparingInt((PlannedActionDraft draft) -> priority(draft.actionType()))
                        .thenComparing(draft -> draft.window().targetDate()))
                .toList();
        List<PlannedActionDraft> resolved = new ArrayList<>();

        for (PlannedActionDraft draft : prioritizedDrafts) {
            PlannedActionDraft candidate = draft;
            if (isHumanContactAction(draft) && !isExplicitOverride(draft)) {
                for (PlannedActionDraft placedDraft : resolved) {
                    if (!isHumanContactAction(placedDraft)) {
                        continue;
                    }

                    candidate = shiftIfTooClose(candidate, placedDraft);
                }
            }
            resolved.add(candidate);
        }

        return resolved.stream()
                .sorted(Comparator.comparing(draft -> draft.window().targetDate()))
                .toList();
    }

    private PlannedActionDraft shiftIfTooClose(PlannedActionDraft candidate, PlannedActionDraft placedDraft) {
        LocalDate placedTargetDate = placedDraft.window().targetDate();
        LocalDate minAllowedTargetDate = workingDayService.addWorkingDays(placedTargetDate, 2);
        if (candidate.window().targetDate().isAfter(workingDayService.nextWorkingDay(placedTargetDate))) {
            return candidate;
        }

        int windowSpanAfterTarget = workingDayDistance(candidate.window().targetDate(), candidate.window().recommendedUntil());
        LocalDate shiftedTargetDate = minAllowedTargetDate;
        LocalDate shiftedFromDate = shiftedTargetDate;
        LocalDate shiftedUntilDate = workingDayService.addWorkingDays(shiftedTargetDate, windowSpanAfterTarget);

        String shiftedReasoningCode = candidate.reasoningCode() == null || candidate.reasoningCode().isBlank()
                ? "COLLISION_SHIFTED"
                : candidate.reasoningCode() + "_COLLISION_SHIFTED";
        String shiftedReasoningDetails = appendCollisionNote(
                candidate.reasoningDetails(),
                placedDraft.actionType(),
                placedTargetDate,
                shiftedTargetDate
        );

        return new PlannedActionDraft(
                candidate.actionType(),
                new PlanningWindow(shiftedFromDate, shiftedTargetDate, shiftedUntilDate),
                candidate.channel(),
                candidate.reminderMode(),
                candidate.targetContact(),
                shiftedReasoningCode,
                candidate.reasoningSummary(),
                shiftedReasoningDetails,
                candidate.schedulingPolicyVersion(),
                candidate.blockedReason()
        );
    }

    private String appendCollisionNote(
            String reasoningDetails,
            ApplicationActionType blockingActionType,
            LocalDate blockingTargetDate,
            LocalDate shiftedTargetDate
    ) {
        String note = "Date moved to " + shiftedTargetDate
                + " to keep one full working day between this action and "
                + blockingActionType
                + " on "
                + blockingTargetDate
                + ".";
        if (reasoningDetails == null || reasoningDetails.isBlank()) {
            return note;
        }
        return reasoningDetails + " " + note;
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

    private boolean isHumanContactAction(PlannedActionDraft draft) {
        return HUMAN_CONTACT_ACTIONS.contains(draft.actionType());
    }

    private boolean isExplicitOverride(PlannedActionDraft draft) {
        return draft.reasoningCode() != null && draft.reasoningCode().startsWith("EXPLICIT_");
    }

    private int priority(ApplicationActionType actionType) {
        return switch (actionType) {
            case FIND_CONTACT -> 0;
            case SEND_CONNECTION_REQUEST -> 1;
            case SEND_NUDGE, NUDGE -> 2;
            case CHECK_PORTAL_STATUS -> 3;
            case FOLLOW_UP_1 -> 4;
            case FOLLOW_UP_2 -> 5;
            case NOTE -> 6;
        };
    }
}

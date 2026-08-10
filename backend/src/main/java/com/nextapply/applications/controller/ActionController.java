package com.nextapply.applications.controller;

import com.nextapply.applications.dto.ActionsBoardResponse;
import com.nextapply.applications.dto.ApplicationActionResponse;
import com.nextapply.applications.dto.CancelActionRequest;
import com.nextapply.applications.dto.CompleteActionRequest;
import com.nextapply.applications.dto.OverdueActionsResponse;
import com.nextapply.applications.dto.RescheduleActionRequest;
import com.nextapply.applications.dto.SkipActionRequest;
import com.nextapply.applications.dto.TodayActionsResponse;
import com.nextapply.applications.service.action.ActionLifecycleService;
import com.nextapply.applications.service.action.ActionQueryService;
import com.nextapply.users.entity.User;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ActionController {

    private final ActionQueryService actionQueryService;
    private final ActionLifecycleService actionLifecycleService;

    @GetMapping("/api/v1/actions/board")
    public ActionsBoardResponse getActionsBoard(@AuthenticationPrincipal User currentUser) {
        return actionQueryService.getActionsBoard(currentUser);
    }

    @GetMapping("/api/v1/actions/today")
    public TodayActionsResponse getTodayActions(@AuthenticationPrincipal User currentUser) {
        return actionQueryService.getTodayActions(currentUser);
    }

    @GetMapping("/api/v1/actions/overdue")
    public OverdueActionsResponse getOverdueActions(@AuthenticationPrincipal User currentUser) {
        return actionQueryService.getOverdueActions(currentUser);
    }

    @PatchMapping("/api/v1/actions/{actionId}/done")
    public ApplicationActionResponse markDone(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID actionId,
            @Valid @RequestBody(required = false) CompleteActionRequest request
    ) {
        return actionLifecycleService.markDone(currentUser, actionId, request);
    }

    @PatchMapping("/api/v1/actions/{actionId}/skipped")
    public ApplicationActionResponse markSkipped(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID actionId,
            @Valid @RequestBody(required = false) SkipActionRequest request
    ) {
        return actionLifecycleService.markSkipped(currentUser, actionId, request == null ? null : request.note());
    }

    @PatchMapping("/api/v1/actions/{actionId}/canceled")
    public ApplicationActionResponse markCanceled(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID actionId,
            @Valid @RequestBody(required = false) CancelActionRequest request
    ) {
        return actionLifecycleService.markCanceled(currentUser, actionId, request == null ? null : request.note());
    }

    @PatchMapping("/api/v1/actions/{actionId}/reschedule")
    public ApplicationActionResponse reschedule(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID actionId,
            @Valid @RequestBody RescheduleActionRequest request
    ) {
        return actionLifecycleService.reschedule(currentUser, actionId, request);
    }
}

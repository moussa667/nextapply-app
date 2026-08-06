package com.nextapply.applications.dto;

import java.util.List;

public record ActionsBoardResponse(
        List<ActionSummaryResponse> todayActions,
        List<ActionSummaryResponse> overdueActions
) {
}

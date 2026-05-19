package com.nextapply.applications.dto;

import java.util.List;

public record OverdueActionsResponse(List<ActionSummaryResponse> actions) {
}

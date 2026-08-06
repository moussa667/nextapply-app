package com.nextapply.admin.dto;

import java.time.LocalDate;

public record AdminDailyMetricPointResponse(
        LocalDate date,
        long count
) {
}

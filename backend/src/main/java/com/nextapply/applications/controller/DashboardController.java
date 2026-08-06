package com.nextapply.applications.controller;

import com.nextapply.applications.dto.DashboardSummaryResponse;
import com.nextapply.applications.service.DashboardService;
import com.nextapply.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public DashboardSummaryResponse getSummary(@AuthenticationPrincipal User currentUser) {
        return dashboardService.getSummary(currentUser);
    }
}

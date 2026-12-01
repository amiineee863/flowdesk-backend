package com.flowdesk.backend.controller;

import com.flowdesk.backend.dto.dashboard.DashboardSummary;
import com.flowdesk.backend.dto.dashboard.PersonalSummary;
import com.flowdesk.backend.security.AuthUser;
import com.flowdesk.backend.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    public DashboardSummary summary() {
        return dashboardService.summary();
    }

    @GetMapping("/me")
    public PersonalSummary me(@AuthenticationPrincipal AuthUser actor) {
        return dashboardService.personal(actor);
    }
}

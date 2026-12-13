package com.intelliflow.controller;

import com.intelliflow.config.CurrentUser;
import com.intelliflow.dto.DashboardDto;
import com.intelliflow.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/dashboard  ->  totals, per-language counts, average score, most used pattern, recent reviews, badges */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public DashboardDto dashboard() {
        return dashboardService.build(CurrentUser.require());
    }
}

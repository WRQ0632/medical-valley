package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.DashboardService;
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

    @GetMapping("/overview")
    @RequirePermission("space:view")
    public ApiResponse<DashboardOverviewResponse> overview() {
        return ApiResponse.success(dashboardService.getDashboardOverview());
    }

    @GetMapping("/chart-data")
    @RequirePermission("space:view")
    public ApiResponse<DashboardChartDataResponse> chartData() {
        return ApiResponse.success(dashboardService.getChartData());
    }
}

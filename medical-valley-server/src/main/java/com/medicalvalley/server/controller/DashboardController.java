package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仪表盘控制器
 * 提供系统仪表盘数据接口，包括概览统计和图表数据
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * 获取仪表盘概览数据
     * 返回系统核心指标的汇总统计数据，如企业数量、空间数量、总收入等
     *
     * @return ApiResponse 包含仪表盘概览数据
     */
    @GetMapping("/overview")
    @RequirePermission("space:view")
    public ApiResponse<DashboardOverviewResponse> overview() {
        return ApiResponse.success(dashboardService.getDashboardOverview());
    }

    /**
     * 获取仪表盘图表数据
     * 返回用于图表展示的时序统计数据，如月度收入趋势、入驻率变化等
     *
     * @return ApiResponse 包含图表数据
     */
    @GetMapping("/chart-data")
    @RequirePermission("space:view")
    public ApiResponse<DashboardChartDataResponse> chartData() {
        return ApiResponse.success(dashboardService.getChartData());
    }
}

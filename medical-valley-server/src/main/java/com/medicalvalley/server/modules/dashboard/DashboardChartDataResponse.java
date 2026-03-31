package com.medicalvalley.server.modules.dashboard;

public record DashboardChartDataResponse(
    int[] spaceTrendData,
    int[] enterpriseGrowthData,
    int[] repairTypeDistribution,
    int parkingUsageRate
) {
}

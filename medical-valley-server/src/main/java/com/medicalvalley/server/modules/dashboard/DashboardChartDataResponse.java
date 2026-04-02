package com.medicalvalley.server.modules.dashboard;

/**
 * 仪表盘图表数据响应。
 * @param spaceTrendData 场地趋势数据
 * @param enterpriseGrowthData 企业增长数据
 * @param repairTypeDistribution 维修类型分布
 * @param parkingUsageRate 车位使用率
 */
public record DashboardChartDataResponse(
    int[] spaceTrendData,
    int[] enterpriseGrowthData,
    int[] repairTypeDistribution,
    int parkingUsageRate
) {
}

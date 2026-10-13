package com.medicalvalley.server.modules.dashboard;

/**
 * 仪表盘图表数据响应。
 * @param months 与趋势数组对齐的月份（YYYY-MM）
 * @param contractTrendData 每月合同签订数量
 * @param enterpriseGrowthData 企业增长数据
 * @param repairTypeDistribution 维修类型分布
 * @param parkingUsageRate 车位使用率
 */
public record DashboardChartDataResponse(
    java.util.List<String> months,
    int[] contractTrendData,
    int[] enterpriseGrowthData,
    int[] repairTypeDistribution,
    int parkingUsageRate
) {
}

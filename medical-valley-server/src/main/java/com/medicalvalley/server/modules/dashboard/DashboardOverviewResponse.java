package com.medicalvalley.server.modules.dashboard;

/**
 * 仪表盘概览响应数据。
 * @param enterpriseCount 企业总数
 * @param spaceUsageRate 场地使用率
 * @param parkingUsageRate 车位使用率
 * @param pendingRepairCount 待处理维修数量
 * @param pendingApplyCount 待处理申请数量
 * @param expiringContractCount 即将到期合同数量
 * @param unreadFeedbackCount 未读反馈数量
 */
public record DashboardOverviewResponse(
    int enterpriseCount,
    int spaceUsageRate,
    int parkingUsageRate,
    int pendingRepairCount,
    long pendingApplyCount,
    long expiringContractCount,
    long unreadFeedbackCount
) {
}

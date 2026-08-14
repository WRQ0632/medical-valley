package com.medicalvalley.server.modules.repair;

/**
 * 报修工单统计响应。
 * 工单表无完成时间字段，因此不提供完成时效，
 * 以各状态工单数量、处理中平均进度和完成率作为真实指标。
 * @param pendingCount 待处理工单数量
 * @param processingCount 处理中工单数量
 * @param completedCount 已完成工单数量
 * @param timeoutCount 超时工单数量
 * @param avgProgress 处理中工单的平均进度（0-100）
 * @param completionRate 工单完成率（已完成/总数，0-100）
 */
public record RepairStatsResponse(
    int pendingCount,
    int processingCount,
    int completedCount,
    int timeoutCount,
    int avgProgress,
    int completionRate
) {
}

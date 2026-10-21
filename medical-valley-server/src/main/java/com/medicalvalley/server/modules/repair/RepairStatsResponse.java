package com.medicalvalley.server.modules.repair;

/**
 * 报修工单统计响应。
 * 保留进度/完成率，同时统计有服务端实际时间记录的有效样本。
 * @param pendingCount 待处理工单数量
 * @param processingCount 处理中工单数量
 * @param completedCount 已完成工单数量
 * @param timeoutCount 超时工单数量
 * @param avgProgress 处理中工单的平均进度（0-100）
 * @param completionRate 工单完成率（已完成/总数，0-100）
 * @param timing 全量实际时效与有效样本数，零样本平均数保持未知
 */
public record RepairStatsResponse(
    int pendingCount,
    int processingCount,
    int completedCount,
    int timeoutCount,
    int avgProgress,
    int completionRate,
    RepairTimingStats timing
) {
    public RepairStatsResponse(int pendingCount, int processingCount, int completedCount, int timeoutCount,
            int avgProgress, int completionRate) {
        this(pendingCount,processingCount,completedCount,timeoutCount,avgProgress,completionRate,null);
    }
}

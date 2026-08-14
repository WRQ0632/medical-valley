package com.medicalvalley.server.modules.repair;

/**
 * 按状态统计的报修工单数量数据。
 * @param status 工单状态
 * @param count 工单数量
 */
public record RepairStatusCount(
    String status,
    long count
) {
}

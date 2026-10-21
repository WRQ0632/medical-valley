package com.medicalvalley.server.modules.repair;

/** 服务端实际记录的报修时间与轨迹；未知历史数据保留为空。 */
public record RepairTiming(
    long id,
    String receivedAt,
    String firstProcessedAt,
    String completedAt
) {}

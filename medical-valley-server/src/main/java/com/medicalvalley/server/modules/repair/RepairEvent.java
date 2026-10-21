package com.medicalvalley.server.modules.repair;

/** 服务端实际记录的报修时间与轨迹；未知历史数据保留为空。 */
public record RepairEvent(
    long id,
    String action,
    String fromStatus,
    String status,
    String fromHandler,
    String handler,
    Integer fromProgress,
    int progress,
    String actor,
    String occurredAt,
    long revision
) {}

package com.medicalvalley.server.modules.repair;

/** 服务端实际记录的报修时间与轨迹；未知历史数据保留为空。 */
public record RepairTimingStats(
    long responseSampleCount,
    Double avgResponseMinutes,
    long completionSampleCount,
    Double avgCompletionMinutes
) {}

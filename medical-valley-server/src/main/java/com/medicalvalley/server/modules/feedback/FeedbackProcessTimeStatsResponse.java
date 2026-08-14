package com.medicalvalley.server.modules.feedback;

import java.util.List;

/**
 * 反馈处理时效统计响应。
 * @param averageProcessTime 全部反馈的平均处理时长（小时）
 * @param byType 按反馈类型分组的平均处理时长列表
 */
public record FeedbackProcessTimeStatsResponse(
    double averageProcessTime,
    List<FeedbackTypeProcessTime> byType
) {
}

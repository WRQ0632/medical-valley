package com.medicalvalley.server.modules.feedback;

/**
 * 按反馈类型统计的平均处理时长数据。
 * @param type 反馈类型
 * @param avgProcessTime 平均处理时长（小时）
 */
public record FeedbackTypeProcessTime(
    String type,
    double avgProcessTime
) {
}

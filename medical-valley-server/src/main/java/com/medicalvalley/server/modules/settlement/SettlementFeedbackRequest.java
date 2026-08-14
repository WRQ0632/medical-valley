package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台意见反馈请求参数。
 * @param feedbackType 反馈类型
 * @param content 反馈内容
 */
public record SettlementFeedbackRequest(
    String feedbackType,
    String content
) {
}

package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台意见反馈数据。
 * @param id 反馈ID
 * @param type 反馈类型
 * @param content 反馈内容
 * @param submitTime 提交时间
 * @param status 处理状态
 * @param processTime 处理时长（小时）
 * @param replyContent 园区回复内容
 */
public record SettlementFeedbackItem(
    String id,
    String type,
    String content,
    String submitTime,
    String status,
    Integer processTime,
    String replyContent
) {
}

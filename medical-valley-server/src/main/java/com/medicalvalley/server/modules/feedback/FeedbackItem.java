package com.medicalvalley.server.modules.feedback;

/**
 * 反馈信息数据。
 * @param id 反馈ID
 * @param userName 用户名
 * @param type 反馈类型
 * @param content 反馈内容
 * @param submitTime 提交时间
 * @param status 处理状态
 * @param processTime 处理时长
 * @param replyContent 园区回复内容
 */
public record FeedbackItem(
    String id,
    String userName,
    String type,
    String content,
    String submitTime,
    String status,
    Integer processTime,
    String replyContent
) {
}

package com.medicalvalley.server.ai.modules;

/**
 * AI 对话记录数据行。
 * @param id 记录ID
 * @param sessionId 会话ID
 * @param userType 用户类型（park / settlement）
 * @param userName 用户名称
 * @param role 角色（user / assistant）
 * @param content 内容
 * @param createdAt 创建时间
 */
public record ChatRecordRow(
    long id,
    String sessionId,
    String userType,
    String userName,
    String role,
    String content,
    String createdAt
) {
}

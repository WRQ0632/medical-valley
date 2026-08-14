package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;

/**
 * AI 聊天请求。
 * @param sessionId 会话ID（多轮对话关联用，首轮传 null 由服务端生成）
 * @param message 用户消息
 */
public record ChatRequest(
    String sessionId,
    @NotBlank(message = "消息不能为空") String message
) {
}

package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * AI 聊天请求。
 * @param sessionId 会话ID（多轮对话关联用，首轮传 null 由服务端生成）
 * @param message 用户消息
 */
public record ChatRequest(
    @Size(max = 36) String sessionId,
    @NotBlank(message = "消息不能为空") @Size(max = 4000, message = "消息不能超过4000字") String message
) {
}

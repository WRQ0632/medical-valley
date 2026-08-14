package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.modules.ChatRequest;
import com.medicalvalley.server.ai.service.AiChatService;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.UserContext;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 管理端 AI 聊天控制器。
 * 园区运营助手（RAG 知识库），登录管理员即可使用，不加 @RequirePermission。
 * 注意：UserContext 是 ThreadLocal，必须在请求线程取出用户后传入 Service（SSE 异步线程取不到）。
 */
@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    /**
     * 管理端流式聊天。
     * 响应为 text/event-stream，事件格式：{"type":"delta"|"done"|"error", ...}
     * @param request 聊天请求（sessionId 可空，message 必填）
     * @return SSE 发射器
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        AuthUser user = UserContext.getCurrentUser();
        return aiChatService.chatPark(user.name(), request);
    }
}

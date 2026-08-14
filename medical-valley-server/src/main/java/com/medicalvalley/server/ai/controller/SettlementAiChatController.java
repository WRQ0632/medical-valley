package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.modules.ChatRequest;
import com.medicalvalley.server.ai.service.AiChatService;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 企业端 AI 聊天控制器。
 * 园区智能客服（RAG 知识库 + 本企业数据工具），走企业端 settlement- token 会话。
 * 注意：UserContext 是 ThreadLocal，必须在请求线程取出用户与 token 后传入 Service（SSE 异步线程取不到）。
 */
@RestController
@RequestMapping("/api/settlement/ai")
public class SettlementAiChatController {

    private final AiChatService aiChatService;

    public SettlementAiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    /**
     * 企业端流式聊天。
     * 响应为 text/event-stream，事件格式：{"type":"delta"|"done"|"error", ...}
     * @param request 聊天请求（sessionId 可空，message 必填）
     * @param httpRequest HTTP 请求（提取登录凭证，供工具调用查询本企业数据）
     * @return SSE 发射器
     */
    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody ChatRequest request, HttpServletRequest httpRequest) {
        SettlementAuthUser user = UserContext.getCurrentUser();
        String authorization = httpRequest.getHeader("Authorization");
        String token = authorization == null ? "" : authorization.replace("Bearer ", "").trim();
        return aiChatService.chatSettlement(token, user.enterpriseName(), request);
    }
}

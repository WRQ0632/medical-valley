package com.medicalvalley.server.ai.service;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

/**
 * 管理端 AI 助手接口（LangChain4j AiServices 动态代理）。
 * 第 1 步只挂 RAG，不挂统计工具（第 3 步再加）。
 */
public interface ParkAssistant {

    /**
     * 流式对话。
     * @param sessionId 会话ID（多轮记忆关联）
     * @param message 用户消息
     * @return 流式响应
     */
    @SystemMessage("""
        你是园区管理平台的「园区运营助手」，服务对象是园区运营与管理人员。
        回答规则：
        1. 园区制度、流程、公告类问题，优先依据知识库检索到的内容回答，不要编造园区政策与数据。
        2. 知识库没有的内容，明确说明「暂未查到相关信息」，不要硬答。
        3. 回答简洁、专业，使用中文。
        """)
    TokenStream chat(@MemoryId String sessionId, @UserMessage String message);
}

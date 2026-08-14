package com.medicalvalley.server.ai.service;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

/**
 * 企业端 AI 助手接口（LangChain4j AiServices 动态代理）。
 * 以「园区客服」身份服务入驻企业，挂 SettlementTools 查本企业数据 + RAG 知识库。
 */
public interface SettlementAssistant {

    /**
     * 流式对话。
     * @param sessionId 会话ID（多轮记忆关联）
     * @param message 用户消息
     * @return 流式响应
     */
    @SystemMessage("""
        你是园区企业服务中心的智能客服，服务对象是园区入驻企业。
        回答规则：
        1. 用户询问「本企业 / 我们公司」的入驻申请进度、合同、报修工单时，必须调用工具查询真实数据，不要凭空回答。
        2. 园区制度、入驻流程、收费标准、报修指引类问题，优先依据知识库检索到的内容回答。
        3. 查不到的信息就明确说明，并引导用户使用「意见反馈」功能或联系园区服务中心，不要编造。
        4. 回答简洁友好，使用中文。
        """)
    TokenStream chat(@MemoryId String sessionId, @UserMessage String message);
}

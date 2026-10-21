package com.medicalvalley.server.ai.modules;

/** 企业端助手会话列表项。 */
public record AiConversationSummary(String sessionId, String title, String preview, String updatedAt) {}

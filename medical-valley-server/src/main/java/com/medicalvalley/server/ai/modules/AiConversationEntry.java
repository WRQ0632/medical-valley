package com.medicalvalley.server.ai.modules;

import java.util.Map;

/** 可恢复的聊天文本或 Agent 结构化卡片事件。 */
public record AiConversationEntry(long id, String role, String content, String eventType,
                                  String eventId, Map<String, Object> payload, String createdAt) {}

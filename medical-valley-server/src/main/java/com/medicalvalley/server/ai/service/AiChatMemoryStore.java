package com.medicalvalley.server.ai.service;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 会话记忆存储。
 * 进程内缓存 + 首次访问从 mv_ai_chat_record 回放：重启后同一会话的多轮上下文不丢失。
 * DB 写入由 ChatRecordService 单独负责（user / assistant 各一条），此处不重复落库。
 */
@Component
public class AiChatMemoryStore implements ChatMemoryStore {

    /** 单会话回放的最大历史条数 */
    private static final int HISTORY_LIMIT = 20;

    private final ChatRecordService chatRecordService;
    private final Map<Object, List<ChatMessage>> cache = new ConcurrentHashMap<>();

    public AiChatMemoryStore(ChatRecordService chatRecordService) {
        this.chatRecordService = chatRecordService;
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        return cache.computeIfAbsent(memoryId,
            id -> new ArrayList<>(chatRecordService.recentMessages(String.valueOf(id), HISTORY_LIMIT)));
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        cache.put(memoryId, new ArrayList<>(messages));
    }

    @Override
    public void deleteMessages(Object memoryId) {
        cache.remove(memoryId);
    }
}

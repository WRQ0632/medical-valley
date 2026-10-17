package com.medicalvalley.server.ai.service;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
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
    // 限制活跃会话数量，避免用户不断新建对话导致进程内记忆无限增长。
    private final Map<Object, List<ChatMessage>> cache = new LinkedHashMap<>(32, 0.75f, true);

    public AiChatMemoryStore(ChatRecordService chatRecordService) {
        this.chatRecordService = chatRecordService;
    }

    @Override
    public synchronized List<ChatMessage> getMessages(Object memoryId) {
        var messages = cache.computeIfAbsent(memoryId,
            id -> new ArrayList<>(chatRecordService.recentMessages(String.valueOf(id), HISTORY_LIMIT)));
        evict();
        return new ArrayList<>(messages);
    }

    /** 更新进程内会话缓存；数据库持久化由 {@link ChatRecordService} 单独负责。 */
    @Override
    public synchronized void updateMessages(Object memoryId, List<ChatMessage> messages) {
        cache.put(memoryId, new ArrayList<>(messages));
        evict();
    }

    /** 从进程内缓存移除指定会话的上下文。 */
    @Override
    public synchronized void deleteMessages(Object memoryId) {
        cache.remove(memoryId);
    }

    private void evict() {
        while (cache.size() > 500) cache.remove(cache.keySet().iterator().next());
    }
}

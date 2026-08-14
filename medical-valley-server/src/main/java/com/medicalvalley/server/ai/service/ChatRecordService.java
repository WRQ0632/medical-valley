package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.mapper.AiChatRecordMapper;
import com.medicalvalley.server.ai.modules.ChatRecordRow;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * AI 对话记录服务。
 * 每轮对话的 user 消息与 assistant 最终全文各落库一条，供审计与多轮记忆回放。
 */
@Service
public class ChatRecordService {

    private final AiChatRecordMapper chatRecordMapper;

    public ChatRecordService(AiChatRecordMapper chatRecordMapper) {
        this.chatRecordMapper = chatRecordMapper;
    }

    /**
     * 写入一条对话记录。
     * @param sessionId 会话ID
     * @param userType 用户类型（park / settlement）
     * @param userName 用户名称
     * @param role 角色（user / assistant）
     * @param content 内容
     */
    public void save(String sessionId, String userType, String userName, String role, String content) {
        chatRecordMapper.insert(sessionId, userType, userName, role, content);
    }

    /**
     * 查询会话最近的若干条记录并转为 LangChain4j 消息列表（多轮记忆用）。
     * @param sessionId 会话ID
     * @param limit 最大条数
     * @return 消息列表（按时间正序）
     */
    public List<ChatMessage> recentMessages(String sessionId, int limit) {
        List<ChatRecordRow> rows = chatRecordMapper.listRecentBySession(sessionId, limit);
        return rows.stream()
            .map(row -> "assistant".equals(row.role())
                ? (ChatMessage) AiMessage.from(row.content())
                : UserMessage.from(row.content()))
            .toList();
    }
}

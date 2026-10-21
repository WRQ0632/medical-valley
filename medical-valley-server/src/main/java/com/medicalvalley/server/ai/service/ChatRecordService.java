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
 * 将user消息和assistant最终全文持久化，供会话恢复与多轮记忆回放。
 * 结构化卡片另以事件保存；聊天记录不等同于防篡改审计档案。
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

    /** 企业端聊天记录额外绑定外部会话 UUID 和已认证账号，供会话列表安全恢复。
     * @param memoryId 服务端派生的会话记忆键
     * @param externalSessionId 外部会话 UUID
     * @param ownerUserId 已认证的企业用户 ID
     * @param userName 用户名称
     * @param role 消息角色
     * @param content 消息正文
     */
    public void saveConversationMessage(String memoryId, String externalSessionId, long ownerUserId,
                                       String userName, String role, String content) {
        chatRecordMapper.insertConversationMessage(memoryId, userName, role, content, ownerUserId, externalSessionId);
    }

    /** 保存与企业账号及会话绑定的结构化卡片事件。
     * @param memoryId 服务端派生的会话记忆键
     * @param externalSessionId 外部会话 UUID
     * @param ownerUserId 已认证的企业用户 ID
     * @param userName 用户名称
     * @param eventType 事件类型
     * @param eventId 事件 ID
     * @param eventPayload 序列化后的事件数据
     */
    public void saveConversationEvent(String memoryId, String externalSessionId, long ownerUserId,
                                     String userName, String eventType, String eventId, String eventPayload) {
        chatRecordMapper.insertConversationEvent(memoryId, userName, ownerUserId, externalSessionId,
            eventType, eventId, eventPayload);
    }

    /**
     * Mapper只选最近的user/assistant文本并按ID正序返回，再转为LangChain4j消息。
     * 结构化事件不进入模型历史；sessionId应由调用方根据已认证身份派生，不能直接信任客户端。
     * @param sessionId 会话ID
     * @param limit 最大条数
     * @return 消息列表（按时间正序）
     */
    public List<ChatMessage> recentMessages(String sessionId, int limit) {
        List<ChatRecordRow> rows = chatRecordMapper.listRecentBySession(sessionId, limit);
        return rows.stream()
            .<ChatMessage>map(row -> "assistant".equals(row.role())
                ? AiMessage.from(row.content())
                : UserMessage.from(row.content()))
            .toList();
    }
}

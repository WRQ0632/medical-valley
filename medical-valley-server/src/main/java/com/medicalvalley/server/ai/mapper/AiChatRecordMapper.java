package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.ChatRecordRow;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * AI 对话记录持久化映射接口。
 * 记录存于 mv_ai_chat_record 表，user / assistant 各一条落库。
 */
@Mapper
public interface AiChatRecordMapper {

    record ConversationEntryRow(long id, String role, String content, String eventType,
                                String eventId, String eventPayload, String createdAt) {}

    /**
     * 写入一条对话记录。
     * @param sessionId 会话ID
     * @param userType 用户类型（park / settlement）
     * @param userName 用户名称
     * @param role 角色（user / assistant）
     * @param content 内容
     * @return 影响行数
     */
    @Insert("""
        INSERT INTO mv_ai_chat_record (session_id, user_type, user_name, role, content)
        VALUES (#{sessionId}, #{userType}, #{userName}, #{role}, #{content})
        """)
    int insert(
        @Param("sessionId") String sessionId,
        @Param("userType") String userType,
        @Param("userName") String userName,
        @Param("role") String role,
        @Param("content") String content
    );

    /** 写入可由企业助手列表恢复的对话文本，owner 和外部 UUID 均由服务端认证/校验。 */
    @Insert("""
        INSERT INTO mv_ai_chat_record
            (session_id, user_type, user_name, role, content, owner_user_id, external_session_id)
        VALUES (#{memoryId}, 'settlement', #{userName}, #{role}, #{content}, #{ownerUserId}, #{externalSessionId})
        """)
    int insertConversationMessage(@Param("memoryId") String memoryId,
                                  @Param("userName") String userName,
                                  @Param("role") String role,
                                  @Param("content") String content,
                                  @Param("ownerUserId") long ownerUserId,
                                  @Param("externalSessionId") String externalSessionId);

    /** 结构化 Agent 卡片事件与普通聊天记录共用自增序列，恢复时保持显示顺序。 */
    @Insert("""
        INSERT INTO mv_ai_chat_record
            (session_id, user_type, user_name, role, content, owner_user_id, external_session_id,
             event_type, event_id, event_payload)
        VALUES (#{memoryId}, 'settlement', #{userName}, 'event', '', #{ownerUserId}, #{externalSessionId},
                #{eventType}, #{eventId}, #{eventPayload})
        """)
    int insertConversationEvent(@Param("memoryId") String memoryId,
                                @Param("userName") String userName,
                                @Param("ownerUserId") long ownerUserId,
                                @Param("externalSessionId") String externalSessionId,
                                @Param("eventType") String eventType,
                                @Param("eventId") String eventId,
                                @Param("eventPayload") String eventPayload);

    @Select("""
        SELECT id, role, content, event_type AS eventType, event_id AS eventId,
               event_payload AS eventPayload,
               DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt
        FROM (
            SELECT id, role, content, event_type, event_id, event_payload, created_at
            FROM mv_ai_chat_record
            WHERE user_type = 'settlement' AND owner_user_id = #{ownerUserId}
              AND external_session_id = #{externalSessionId}
            ORDER BY id DESC LIMIT 500
        ) recent
        ORDER BY id
        """)
    List<ConversationEntryRow> listConversationEntries(@Param("ownerUserId") long ownerUserId,
                                                        @Param("externalSessionId") String externalSessionId);

    @Select("""
        SELECT event_type AS eventType, event_payload AS eventPayload
        FROM mv_ai_chat_record
        WHERE user_type = 'settlement' AND owner_user_id = #{ownerUserId}
          AND external_session_id = #{externalSessionId} AND event_id = #{eventId} AND role = 'event'
        LIMIT 1
        """)
    EventRow findConversationEvent(@Param("ownerUserId") long ownerUserId,
                                  @Param("externalSessionId") String externalSessionId,
                                  @Param("eventId") String eventId);

    record EventRow(String eventType, String eventPayload) {}

    @Update("""
        UPDATE mv_ai_chat_record SET event_payload = #{eventPayload}
        WHERE user_type = 'settlement' AND owner_user_id = #{ownerUserId}
          AND external_session_id = #{externalSessionId} AND event_id = #{eventId} AND role = 'event'
        """)
    int updateConversationEvent(@Param("ownerUserId") long ownerUserId,
                                @Param("externalSessionId") String externalSessionId,
                                @Param("eventId") String eventId,
                                @Param("eventPayload") String eventPayload);

    /**
     * 查询会话最近的若干条记录（按时间正序返回）。
     * @param sessionId 会话ID
     * @param limit 最大条数
     * @return 对话记录列表
     */
    @Select("""
        SELECT id, session_id, user_type, user_name, role, content,
               DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s') AS createdAt
        FROM (
            SELECT id, session_id, user_type, user_name, role, content, created_at
            FROM mv_ai_chat_record
            WHERE session_id = #{sessionId} AND role IN ('user', 'assistant')
            ORDER BY id DESC
            LIMIT #{limit}
        ) t
        ORDER BY id
        """)
    List<ChatRecordRow> listRecentBySession(@Param("sessionId") String sessionId, @Param("limit") int limit);
}

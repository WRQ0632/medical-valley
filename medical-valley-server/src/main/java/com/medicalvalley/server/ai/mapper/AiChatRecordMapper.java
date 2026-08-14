package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.ChatRecordRow;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * AI 对话记录持久化映射接口。
 * 记录存于 mv_ai_chat_record 表，user / assistant 各一条落库。
 */
@Mapper
public interface AiChatRecordMapper {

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
            WHERE session_id = #{sessionId}
            ORDER BY id DESC
            LIMIT #{limit}
        ) t
        ORDER BY id
        """)
    List<ChatRecordRow> listRecentBySession(@Param("sessionId") String sessionId, @Param("limit") int limit);
}

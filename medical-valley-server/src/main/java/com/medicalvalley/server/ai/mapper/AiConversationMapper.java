package com.medicalvalley.server.ai.mapper;

import com.medicalvalley.server.ai.modules.AiConversationSummary;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 企业端助手会话索引；所有查询和修改都必须带认证得到的 owner_user_id。 */
@Mapper
public interface AiConversationMapper {
    /** 会话索引中的归属信息。 */
    record Row(String sessionId, long ownerUserId, String title) {}

    /**
     * 按会话 ID 查询索引行，供服务层核对会话归属。
     * @param sessionId 会话 ID
     * @return 索引行；不存在时返回 {@code null}
     */
    @Select("SELECT session_id AS sessionId, owner_user_id AS ownerUserId, title FROM mv_ai_conversation WHERE session_id=#{sessionId} LIMIT 1")
    Row find(@Param("sessionId") String sessionId);

    /**
     * 创建企业用户的会话索引。
     * @param sessionId 会话 ID
     * @param ownerUserId 从认证会话取得的所有者用户 ID
     * @param title 会话标题
     * @param preview 最近一条对话摘要
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_ai_conversation(session_id, owner_user_id, title, preview)
        VALUES(#{sessionId}, #{ownerUserId}, #{title}, #{preview})
        """)
    int insert(@Param("sessionId") String sessionId, @Param("ownerUserId") long ownerUserId,
               @Param("title") String title, @Param("preview") String preview);

    /**
     * 更新会话摘要；仅将默认标题替换为首次生成的标题。
     * @param sessionId 会话 ID
     * @param ownerUserId 会话所有者用户 ID
     * @param title 新标题
     * @param preview 最近一条对话摘要
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_ai_conversation
        SET title = CASE WHEN title = '新对话' THEN #{title} ELSE title END,
            preview = #{preview}, updated_at = CURRENT_TIMESTAMP(6)
        WHERE session_id = #{sessionId} AND owner_user_id = #{ownerUserId}
        """)
    int touch(@Param("sessionId") String sessionId, @Param("ownerUserId") long ownerUserId,
              @Param("title") String title, @Param("preview") String preview);

    /**
     * 查询指定企业用户最近更新的会话。
     * @param ownerUserId 从认证会话取得的所有者用户 ID
     * @return 按更新时间倒序排列的会话摘要，最多 50 条
     */
    @Select("""
        SELECT session_id AS sessionId, title, preview,
               DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s') AS updatedAt
        FROM mv_ai_conversation
        WHERE owner_user_id = #{ownerUserId}
        ORDER BY updated_at DESC, session_id DESC
        LIMIT 50
        """)
    List<AiConversationSummary> listRecent(@Param("ownerUserId") long ownerUserId);
}

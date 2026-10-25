package com.medicalvalley.server.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 登录会话持久化映射接口。
 * 会话存于 mv_session 表，TTL 为 8 小时；
 * 写入和有效会话读取时批量清理过期记录，读取失效令牌时删除对应记录，不依赖定时任务。
 */
@Mapper
public interface SessionMapper {

    /**
     * 写入或覆盖会话，过期时间重置为当前时间 + 8 小时。
     * @param token 会话Token
     * @param userType 用户类型（park / settlement）
     * @param userId 用户 ID；未提供时为 {@code null}
     * @param payload 用户信息JSON
     * @return 影响行数
     */
    @Insert("""
        INSERT INTO mv_session (token, user_type, user_id, payload, expires_at)
        VALUES (#{token}, #{userType}, #{userId}, #{payload}, DATE_ADD(NOW(), INTERVAL 8 HOUR))
        ON DUPLICATE KEY UPDATE
          user_id = VALUES(user_id),
          payload = VALUES(payload),
          created_at = NOW(),
          expires_at = VALUES(expires_at)
        """)
    int upsertSession(
        @Param("token") String token,
        @Param("userType") String userType,
        @Param("userId") Long userId,
        @Param("payload") String payload
    );

    /**
     * 查询未过期会话的用户信息JSON。
     * @param token 会话Token
     * @param userType 用户类型（park / settlement）
     * @return 用户信息JSON；不存在或已过期返回 null
     */
    @Select("""
        SELECT payload FROM mv_session
        WHERE token = #{token}
          AND user_type = #{userType}
          AND expires_at > NOW()
        """)
    String findValidPayload(@Param("token") String token, @Param("userType") String userType);

    /** 账号锁之后的当前读：绕过事务快照/一级缓存，不能复活被重置撤销的Token。 */
    @Select("SELECT user_id FROM mv_session WHERE token = #{token} AND user_type = #{userType} AND expires_at > NOW() FOR UPDATE")
    @org.apache.ibatis.annotations.Options(useCache=false, flushCache=org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE)
    Long lockValidUserId(@Param("token") String token, @Param("userType") String userType);

    /**
     * 删除指定会话。
     * @param token 会话Token
     * @param userType 用户类型（park / settlement）
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_session WHERE token = #{token} AND user_type = #{userType}")
    int deleteSession(@Param("token") String token, @Param("userType") String userType);

    /**
     * 删除指定用户除保留 token 外的全部会话（改密后踢掉其他登录态）。
     * @param userId 用户ID
     * @param userType 用户类型（park / settlement）
     * @param keepToken 需要保留的当前会话Token；为 null 时删除该用户全部会话
     * @return 删除行数
     */
    @Delete("""
        DELETE FROM mv_session
        WHERE user_id = #{userId}
          AND user_type = #{userType}
          AND (#{keepToken} IS NULL OR token <> #{keepToken})
        """)
    int deleteUserSessions(@Param("userId") long userId, @Param("userType") String userType, @Param("keepToken") String keepToken);

    /**
     * 清理所有已过期会话；由服务层在写入和有效会话读取路径调用。
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_session WHERE expires_at <= NOW()")
    int deleteExpiredSessions();
}

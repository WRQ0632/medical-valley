package com.medicalvalley.server.service.session;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.mapper.SessionMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * 基于 MySQL 的会话持久化实现（mv_session 表）。
 * 管理端与企业端会话共表，按 user_type 区分，用户信息以 JSON 存入 payload 列；
 * 服务重启后登录态不丢失，InMemorySessionService 保留作回退。
 */
@Primary
@Service
public class DbSessionService implements SessionService {

    private static final String USER_TYPE_PARK = "park";
    private static final String USER_TYPE_SETTLEMENT = "settlement";

    private final SessionMapper sessionMapper;
    private final ObjectMapper objectMapper;

    public DbSessionService(SessionMapper sessionMapper, ObjectMapper objectMapper) {
        this.sessionMapper = sessionMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public void saveAdminSession(String token, AuthUser user) {
        saveSession(token, USER_TYPE_PARK, user.userId(), user);
    }

    @Override
    public AuthUser getAdminUser(String token) {
        return readSession(token, USER_TYPE_PARK, AuthUser.class);
    }

    @Override
    public void removeAdminSession(String token) {
        sessionMapper.deleteSession(token, USER_TYPE_PARK);
    }

    @Override
    public void removeOtherAdminSessions(long userId, String keepToken) {
        sessionMapper.deleteUserSessions(userId, USER_TYPE_PARK, keepToken);
    }

    @Override
    public void saveSettlementSession(String token, SettlementAuthUser user) {
        saveSession(token, USER_TYPE_SETTLEMENT, user.enterpriseUserId(), user);
    }

    @Override
    public SettlementAuthUser getSettlementUser(String token) {
        return readSession(token, USER_TYPE_SETTLEMENT, SettlementAuthUser.class);
    }

    @Override
    public void removeSettlementSession(String token) {
        sessionMapper.deleteSession(token, USER_TYPE_SETTLEMENT);
    }

    @Override
    public void removeOtherSettlementSessions(long userId, String keepToken) {
        sessionMapper.deleteUserSessions(userId, USER_TYPE_SETTLEMENT, keepToken);
    }

    private void saveSession(String token, String userType, Long userId, Object user) {
        try {
            sessionMapper.upsertSession(token, userType, userId, objectMapper.writeValueAsString(user));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("会话序列化失败", e);
        }
        sessionMapper.deleteExpiredSessions();
    }

    private <T> T readSession(String token, String userType, Class<T> userClass) {
        String payload = sessionMapper.findValidPayload(token, userType);
        if (payload == null) {
            // 惰性清理：过期或无效行顺带删除
            sessionMapper.deleteSession(token, userType);
            return null;
        }
        sessionMapper.deleteExpiredSessions();
        try {
            return objectMapper.readValue(payload, userClass);
        } catch (JsonProcessingException e) {
            sessionMapper.deleteSession(token, userType);
            return null;
        }
    }
}

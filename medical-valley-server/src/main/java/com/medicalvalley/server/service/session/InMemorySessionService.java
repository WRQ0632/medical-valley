package com.medicalvalley.server.service.session;

import com.medicalvalley.server.modules.auth.AuthSession;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.modules.settlement.SettlementSession;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * 内存会话实现（ConcurrentHashMap）。
 * 当前由 DbSessionService（@Primary，MySQL 持久化）生效，本类保留作回退/测试。
 */
@Service
public class InMemorySessionService implements SessionService {

    private static final long SESSION_TTL_MS = 8L * 60 * 60 * 1000; // 8 hours

    private final Map<String, AuthSession> adminSessions = new ConcurrentHashMap<>();
    private final Map<String, SettlementSession> settlementSessions = new ConcurrentHashMap<>();

    @Override
    public void saveAdminSession(String token, AuthUser user) {
        adminSessions.put(token, new AuthSession(user, System.currentTimeMillis() + SESSION_TTL_MS));
    }

    @Override
    public AuthUser getAdminUser(String token) {
        AuthSession session = adminSessions.get(token);
        if (session == null) {
            return null;
        }
        if (session.isExpired()) {
            adminSessions.remove(token);
            return null;
        }
        return session.user();
    }

    @Override
    public void removeAdminSession(String token) {
        adminSessions.remove(token);
    }

    @Override
    public void removeOtherAdminSessions(long userId, String keepToken) {
        adminSessions.entrySet().removeIf(entry ->
            !entry.getKey().equals(keepToken)
                && entry.getValue().user().userId() != null
                && entry.getValue().user().userId() == userId);
    }

    @Override
    public void saveSettlementSession(String token, SettlementAuthUser user) {
        settlementSessions.put(token, new SettlementSession(user, System.currentTimeMillis() + SESSION_TTL_MS));
    }

    @Override
    public SettlementAuthUser getSettlementUser(String token) {
        SettlementSession session = settlementSessions.get(token);
        if (session == null) {
            return null;
        }
        if (session.isExpired()) {
            settlementSessions.remove(token);
            return null;
        }
        return session.user();
    }

    @Override
    public void removeSettlementSession(String token) {
        settlementSessions.remove(token);
    }

    @Override
    public void removeOtherSettlementSessions(long userId, String keepToken) {
        settlementSessions.entrySet().removeIf(entry ->
            !entry.getKey().equals(keepToken)
                && entry.getValue().user().enterpriseUserId() != null
                && entry.getValue().user().enterpriseUserId() == userId);
    }
}

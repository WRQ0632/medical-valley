package com.medicalvalley.server.service.session;

import com.medicalvalley.server.modules.auth.AuthSession;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.modules.settlement.SettlementSession;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Primary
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
}

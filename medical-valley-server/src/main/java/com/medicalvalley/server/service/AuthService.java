package com.medicalvalley.server.service;

import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import com.medicalvalley.server.modules.auth.AuthSession;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.auth.LoginResponse;
import com.medicalvalley.server.security.PasswordHasher;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public AuthService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
    }

    public LoginResponse login(LoginRequest request) {
        String username = request.username().trim();
        String rawPassword = request.password().trim();
        AdminAuthRecord admin = parkQueryMapper.findAdminAuthByAccount(username);
        if (admin == null || !"enabled".equalsIgnoreCase(admin.status())) {
            throw new IllegalArgumentException("账号或密码错误，或当前账号已被禁用");
        }
        if (!passwordHasher.matches(rawPassword, admin.passwordHash())) {
            throw new IllegalArgumentException("账号或密码错误，或当前账号已被禁用");
        }
        if (passwordHasher.needsUpgrade(admin.passwordHash())) {
            parkQueryMapper.updateAdminPassword(admin.id(), passwordHasher.hash(rawPassword));
        }

        String token = "park-" + UUID.randomUUID();
        parkQueryMapper.updateAdminLastLogin(admin.id());
        AuthUser user = new AuthUser(admin.name(), admin.role());
        sessions.put(token, new AuthSession(user, System.currentTimeMillis() + 8L * 60 * 60 * 1000));
        return new LoginResponse(token, user);
    }

    public AuthUser getCurrentUser(String token) {
        return requireCurrentUser(token);
    }

    public AuthUser requireCurrentUser(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        if (session.isExpired()) {
            sessions.remove(token);
            throw new IllegalArgumentException("登录已过期，请重新登录");
        }
        return session.user();
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }
}

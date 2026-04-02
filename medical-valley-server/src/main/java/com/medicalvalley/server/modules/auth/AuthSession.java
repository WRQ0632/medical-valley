package com.medicalvalley.server.modules.auth;

/**
 * 认证会话信息。
 * @param user 当前用户
 * @param expiresAt 过期时间戳
 */
public record AuthSession(AuthUser user, long expiresAt) {

    public boolean isExpired() {
        return System.currentTimeMillis() >= expiresAt;
    }
}

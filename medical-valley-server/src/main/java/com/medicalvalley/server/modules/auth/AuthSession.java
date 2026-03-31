package com.medicalvalley.server.modules.auth;

public record AuthSession(AuthUser user, long expiresAt) {

    public boolean isExpired() {
        return System.currentTimeMillis() >= expiresAt;
    }
}

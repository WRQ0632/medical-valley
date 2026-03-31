package com.medicalvalley.server.modules.auth;

public record LoginResponse(String token, AuthUser user) {
}

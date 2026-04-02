package com.medicalvalley.server.modules.auth;

/**
 * 登录响应数据。
 * @param token 访问令牌
 * @param user 当前用户信息
 */
public record LoginResponse(String token, AuthUser user) {
}

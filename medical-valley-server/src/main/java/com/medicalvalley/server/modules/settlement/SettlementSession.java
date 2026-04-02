package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台会话信息。
 * @param user 当前用户
 * @param expireTime 过期时间戳
 */
public record SettlementSession(SettlementAuthUser user, long expireTime) {
    public boolean isExpired() {
        return System.currentTimeMillis() > expireTime;
    }
}

package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台登录响应数据。
 * @param token 访问令牌
 * @param user 用户信息
 * @param applyId 申请ID
 */
public record SettlementLoginResponse(
    String token,
    SettlementAuthUser user,
    Long applyId
) {}
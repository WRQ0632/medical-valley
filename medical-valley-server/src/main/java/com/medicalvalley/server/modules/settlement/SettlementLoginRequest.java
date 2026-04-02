package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台登录请求参数。
 * @param account 账号
 * @param password 密码
 */
public record SettlementLoginRequest(
    String account,
    String password
) {}
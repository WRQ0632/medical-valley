package com.medicalvalley.server.modules.settlement;

import jakarta.validation.constraints.NotBlank;

/**
 * 入驻平台登录请求参数。
 * @param account 账号
 * @param password 密码
 */
public record SettlementLoginRequest(
    @NotBlank(message = "账号不能为空") String account,
    @NotBlank(message = "密码不能为空") String password
) {}

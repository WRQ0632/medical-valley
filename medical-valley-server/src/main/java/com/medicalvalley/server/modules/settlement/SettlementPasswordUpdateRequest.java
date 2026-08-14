package com.medicalvalley.server.modules.settlement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 入驻平台修改密码请求参数。
 * @param oldPassword 原密码
 * @param newPassword 新密码
 */
public record SettlementPasswordUpdateRequest(
    @NotBlank(message = "原密码不能为空") String oldPassword,
    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, message = "新密码至少6位") String newPassword
) {
}

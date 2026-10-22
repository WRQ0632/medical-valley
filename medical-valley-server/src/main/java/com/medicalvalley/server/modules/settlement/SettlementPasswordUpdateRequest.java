package com.medicalvalley.server.modules.settlement;

import com.medicalvalley.server.security.NewPassword;
import jakarta.validation.constraints.NotBlank;

/**
 * 入驻平台修改密码请求参数。
 * @param oldPassword 原密码
 * @param newPassword 新密码
 */
public record SettlementPasswordUpdateRequest(
    @NotBlank(message = "原密码不能为空") String oldPassword,
    @NotBlank(message = "新密码不能为空")
    @NewPassword String newPassword
) {
}

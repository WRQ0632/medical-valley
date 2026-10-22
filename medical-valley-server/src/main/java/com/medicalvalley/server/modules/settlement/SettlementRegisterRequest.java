package com.medicalvalley.server.modules.settlement;

import com.medicalvalley.server.security.NewPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 入驻平台注册请求参数。
 * @param account 账号
 * @param password 密码
 * @param enterpriseName 企业名称
 * @param contactName 联系人姓名
 * @param phone 联系电话
 */
public record SettlementRegisterRequest(
    @NotBlank(message = "账号不能为空")
    @Size(min = 4, max = 64, message = "账号长度须为4~64位")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "账号只能包含字母、数字和下划线") String account,
    @NotBlank(message = "密码不能为空")
    @NewPassword String password,
    @NotBlank(message = "企业名称不能为空")
    @Size(max = 128, message = "企业名称过长") String enterpriseName,
    @NotBlank(message = "联系人姓名不能为空")
    @Size(max = 32, message = "联系人姓名过长") String contactName,
    @NotBlank(message = "联系电话不能为空")
    @Size(max = 20, message = "联系电话过长") String phone
) {}

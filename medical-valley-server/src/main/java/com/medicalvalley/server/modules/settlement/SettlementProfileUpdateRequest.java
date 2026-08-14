package com.medicalvalley.server.modules.settlement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 入驻平台企业资料更新请求参数。
 * 企业名称与账号不允许修改（关联数据按企业名匹配）。
 * @param contactName 联系人姓名
 * @param phone 联系电话
 */
public record SettlementProfileUpdateRequest(
    @NotBlank(message = "联系人不能为空") String contactName,
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确") String phone
) {
}

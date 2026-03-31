package com.medicalvalley.server.modules.apply;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ApplyUpsertRequest(
    @NotBlank(message = "企业名称不能为空") String name,
    @NotBlank(message = "联系人不能为空") String contact,
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确") String phone,
    @NotBlank(message = "申请日期不能为空") String applyDate,
    @NotBlank(message = "状态不能为空") String status,
    String reason
) {
}

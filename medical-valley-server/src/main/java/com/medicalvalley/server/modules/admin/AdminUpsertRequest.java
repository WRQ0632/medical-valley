package com.medicalvalley.server.modules.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AdminUpsertRequest(
    @NotBlank(message = "账号不能为空") String account,
    String password,
    @NotBlank(message = "姓名不能为空") String name,
    @NotBlank(message = "角色不能为空") String role,
    @NotBlank(message = "部门不能为空") String department,
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String phone,
    @NotBlank(message = "状态不能为空") String status
) {
}

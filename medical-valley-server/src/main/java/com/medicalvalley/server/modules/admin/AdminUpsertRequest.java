package com.medicalvalley.server.modules.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 管理员创建/更新请求参数。
 * @param account 账号
 * @param password 密码
 * @param name 姓名
 * @param role 角色
 * @param department 部门
 * @param phone 手机号
 * @param status 状态
 */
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

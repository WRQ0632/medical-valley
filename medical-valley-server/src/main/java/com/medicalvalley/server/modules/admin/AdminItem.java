package com.medicalvalley.server.modules.admin;

/**
 * 管理员信息数据。
 * @param id 管理员ID
 * @param account 账号
 * @param name 姓名
 * @param role 角色
 * @param department 部门
 * @param phone 手机号
 * @param lastLogin 最后登录时间
 * @param status 状态
 */
public record AdminItem(
    long id,
    String account,
    String name,
    String role,
    String department,
    String phone,
    String lastLogin,
    String status
) {
}

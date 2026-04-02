package com.medicalvalley.server.modules.auth;

/**
 * 管理员认证记录。
 * @param id 管理员ID
 * @param account 账号
 * @param passwordHash 密码哈希
 * @param name 姓名
 * @param role 角色
 * @param department 部门
 * @param status 状态
 */
public record AdminAuthRecord(
    long id,
    String account,
    String passwordHash,
    String name,
    String role,
    String department,
    String status
) {}
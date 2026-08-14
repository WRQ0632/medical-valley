package com.medicalvalley.server.modules.admin;

/**
 * 按角色统计的管理员数量。
 * @param role 角色编码
 * @param count 管理员数量
 */
public record AdminRoleCount(
    String role,
    long count
) {
}

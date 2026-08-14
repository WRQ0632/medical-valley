package com.medicalvalley.server.modules.admin;

/**
 * 按部门统计的管理员数量。
 * @param department 部门
 * @param count 管理员数量
 */
public record AdminDepartmentCount(
    String department,
    long count
) {
}

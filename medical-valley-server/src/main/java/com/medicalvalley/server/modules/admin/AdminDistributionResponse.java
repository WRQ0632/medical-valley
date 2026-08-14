package com.medicalvalley.server.modules.admin;

import java.util.List;

/**
 * 管理员分布统计数据。
 * 列表分页后，管理员页的角色/部门分布图表不再依赖当前页数据，改由本接口全量聚合。
 * @param roles 各角色管理员数量
 * @param departments 各部门管理员数量
 */
public record AdminDistributionResponse(
    List<AdminRoleCount> roles,
    List<AdminDepartmentCount> departments
) {
}

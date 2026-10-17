package com.medicalvalley.server.mapper;

import org.apache.ibatis.annotations.Select;

/**
 * 轻量健康检查查询。
 */
public interface HealthQueries {

    /**
     * 轻量探活查询，验证数据库连通性（不访问任何业务表）。
     * @return 固定返回 1
     */
    @Select("SELECT 1")
    int ping();
}

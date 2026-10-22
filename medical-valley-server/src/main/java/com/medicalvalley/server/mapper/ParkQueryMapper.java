package com.medicalvalley.server.mapper;

import org.apache.ibatis.annotations.Mapper;

/**
 * 聚合业务查询接口，保留兼容注入类型；注解 SQL 按领域声明在独立接口中。
 */
@Mapper
public interface ParkQueryMapper extends HealthQueries, PasswordLifecycleQueries,
    IdSequenceQueries,
    AdminQueries,
    EnterpriseQueries,
    ContractQueries,
    ApplyQueries,
    DashboardQueries,
    SpaceQueries,
    ParkingQueries,
    RepairQueries,
    RepairHistoryQueries,
    NoticeQueries,
    FeedbackQueries,
    SettlementQueries {
}

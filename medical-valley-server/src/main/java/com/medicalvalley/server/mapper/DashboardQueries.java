package com.medicalvalley.server.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 仪表盘聚合与趋势查询。
 */
public interface DashboardQueries {

    /**
     * 统计企业总数。
     * @return 企业数量
     */
    @Select("SELECT COUNT(*) FROM mv_enterprise")
    int countEnterprises();

    /**
     * 统计已使用的场地数量。
     * @return 已使用场地数量
     */
    @Select("SELECT COUNT(*) FROM mv_space WHERE status IN ('reserved', 'in-use')")
    int countUsedSpaces();

    /**
     * 统计场地总数。
     * @return 场地总数
     */
    @Select("SELECT COUNT(*) FROM mv_space")
    int countSpaces();

    /**
     * 统计已占用的车位数量。
     * @return 已占用车位数量
     */
    @Select("SELECT COUNT(*) FROM mv_parking_space WHERE status = 'occupied'")
    int countOccupiedParking();

    /**
     * 统计车位总数。
     * @return 车位总数
     */
    @Select("SELECT COUNT(*) FROM mv_parking_space")
    int countParkingSpaces();

    /**
     * 统计待处理的维修工单数量。
     * @return 待处理维修工单数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE status IN ('pending', 'processing', 'timeout')")
    int countPendingRepairs();

    /**
     * 统计水管维修类型数量。
     * @return 水管维修数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'water'")
    int countRepairsByTypeWater();

    /**
     * 统计空调维修类型数量。
     * @return 空调维修数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'ac'")
    int countRepairsByTypeAc();

    /**
     * 统计消防维修类型数量。
     * @return 消防维修数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'fire'")
    int countRepairsByTypeFire();

    /**
     * 统计门禁维修类型数量。
     * @return 门禁维修数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type = 'access'")
    int countRepairsByTypeAccess();

    /**
     * 统计其他维修类型数量。
     * @return 其他维修数量
     */
    @Select("SELECT COUNT(*) FROM mv_repair_order WHERE repair_type NOT IN ('water', 'ac', 'fire', 'access')")
    int countRepairsByTypeOther();

    /**
     * 统计待处理的申请数量。
     * @return 待处理申请数量
     */
    @Select("SELECT COUNT(*) FROM mv_apply_record WHERE status IN ('pending', 'processing')")
    long countPendingApplies();

    /**
     * 统计即将到期的合同数量。
     * @return 即将到期合同数量
     */
    @Select("SELECT COUNT(*) FROM mv_contract WHERE status = 'expiring'")
    long countExpiringContracts();

    /**
     * 统计未读的反馈数量。
     * @return 未读反馈数量
     */
    @Select("SELECT COUNT(*) FROM mv_feedback WHERE status IN ('pending', 'processing')")
    long countUnreadFeedback();

    record MonthlyCount(String month, int count) {}

    /**
     * 查询近6个月的企业增长趋势。
     * @return 每月企业增长数量列表
     */
    @Select("""
        SELECT DATE_FORMAT(entry_date, '%Y-%m') AS month, COUNT(*) AS count FROM mv_enterprise
        WHERE entry_date >= #{start} AND entry_date < #{end}
        GROUP BY DATE_FORMAT(entry_date, '%Y-%m')
        ORDER BY DATE_FORMAT(entry_date, '%Y-%m')
        """)
    List<MonthlyCount> listEnterpriseGrowthByMonth(@Param("start") java.time.LocalDate start, @Param("end") java.time.LocalDate end);

    /**
     * 查询近6个月的合同签订趋势。
     * @return 每月合同签订数量列表
     */
    @Select("""
        SELECT DATE_FORMAT(signing_date, '%Y-%m') AS month, COUNT(*) AS count FROM mv_contract
        WHERE signing_date >= #{start} AND signing_date < #{end}
        GROUP BY DATE_FORMAT(signing_date, '%Y-%m')
        ORDER BY DATE_FORMAT(signing_date, '%Y-%m')
        """)
    List<MonthlyCount> listContractTrendByMonth(@Param("start") java.time.LocalDate start, @Param("end") java.time.LocalDate end);
}

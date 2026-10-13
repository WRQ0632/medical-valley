package com.medicalvalley.server.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 定时任务状态流转映射接口。
 * 提供合同到期状态（expiring/expired）与维修工单超时状态（timeout）的批量自动流转更新。
 */
@Mapper
public interface StatusJobMapper {

    /**
     * 将到期日已过的合同标记为「已过期（expired）」。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_contract
        SET status = 'expired'
        WHERE status IN ('active', 'expiring')
          AND expire_date < CURDATE()
        """)
    int expireContracts();

    /**
     * 将到期日在未来指定天数内的履约中合同标记为「即将到期（expiring）」。
     * @param days 临期阈值天数
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_contract
        SET status = 'expiring'
        WHERE status = 'active'
          AND expire_date >= CURDATE()
          AND expire_date <= DATE_ADD(CURDATE(), INTERVAL #{days} DAY)
        """)
    int markContractsExpiring(@Param("days") int days);

    /**
     * 将提交超过指定小时数仍未完成的工单标记为「超时（timeout）」。
     * @param hours 超时阈值小时数
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_repair_order
        SET status = 'timeout', revision = revision + 1
        WHERE status IN ('pending', 'processing')
          AND submit_time < DATE_SUB(NOW(), INTERVAL #{hours} HOUR)
        """)
    int timeoutRepairOrders(@Param("hours") int hours);
}

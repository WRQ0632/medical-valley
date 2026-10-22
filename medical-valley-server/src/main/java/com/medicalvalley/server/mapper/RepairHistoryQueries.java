package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.repair.*;
import java.util.List;
import org.apache.ibatis.annotations.*;

/** 报修轨迹与实际时间；写入由Service事务及工单行锁保护。 */
public interface RepairHistoryQueries {
    /** 实际时间允许为空；返回字段格式化到秒，统计计算仍使用数据库微秒值。 */
    @Select("""
        SELECT id, DATE_FORMAT(received_at,'%Y-%m-%d %H:%i:%s') AS receivedAt,
               DATE_FORMAT(first_processed_at,'%Y-%m-%d %H:%i:%s') AS firstProcessedAt,
               DATE_FORMAT(completed_at,'%Y-%m-%d %H:%i:%s') AS completedAt
        FROM mv_repair_order WHERE id=#{id}
        """)
    RepairTiming repairTiming(@Param("id") long id);

    @Select("""
        SELECT id, action, from_status AS fromStatus, status, from_handler AS fromHandler,
               handler_name AS handler, from_progress AS fromProgress, progress,
               actor_name AS actor, DATE_FORMAT(occurred_at,'%Y-%m-%d %H:%i:%s') AS occurredAt, revision
        FROM mv_repair_event WHERE repair_id=#{id} ORDER BY revision DESC LIMIT 100
        """)
    List<RepairEvent> repairEvents(@Param("id") long id);

    /** 从更新后的工单取revision与后值；调用方须持有工单锁并与状态写入共用事务。 */
    @Insert("""
        INSERT INTO mv_repair_event(repair_id, revision, action, from_status, status,
            from_handler, handler_name, from_progress, progress, actor_name)
        SELECT id, revision, #{action}, #{fromStatus}, status,
            #{fromHandler}, handler_name, #{fromProgress}, progress, #{actor}
        FROM mv_repair_order WHERE id=#{id}
        """)
    int recordRepairEvent(@Param("id") long id, @Param("action") String action,
        @Param("fromStatus") String fromStatus, @Param("fromHandler") String fromHandler,
        @Param("fromProgress") Integer fromProgress, @Param("actor") String actor);

    /** 全量有效样本平均耗时，单位分钟；零样本AVG为null，零分钟仍是有效值。 */
    @Select("""
        SELECT COUNT(CASE WHEN received_at IS NOT NULL AND first_processed_at >= received_at THEN 1 END) AS responseSampleCount,
          AVG(CASE WHEN received_at IS NOT NULL AND first_processed_at >= received_at
            THEN TIMESTAMPDIFF(MICROSECOND, received_at, first_processed_at)/60000000.0 END) AS avgResponseMinutes,
          COUNT(CASE WHEN status='completed' AND received_at IS NOT NULL AND completed_at >= received_at THEN 1 END) AS completionSampleCount,
          AVG(CASE WHEN status='completed' AND received_at IS NOT NULL AND completed_at >= received_at
            THEN TIMESTAMPDIFF(MICROSECOND, received_at, completed_at)/60000000.0 END) AS avgCompletionMinutes
        FROM mv_repair_order
        """)
    RepairTimingStats repairTimingStats();

    @Select("""
        SELECT COUNT(*) FROM mv_repair_order WHERE id=#{id} AND
          ((#{enterpriseId} IS NOT NULL AND enterprise_id=#{enterpriseId})
           OR (enterprise_id IS NULL AND owner_user_id=#{ownerId}))
        """)
    long countVisibleRepair(@Param("id") long id, @Param("enterpriseId") Long enterpriseId,
        @Param("ownerId") long ownerId);

    /** 候选扫描不取锁；提交时间索引仅用于发现候选，不与人工主键更新形成反向锁序。 */
    @Select("""
        SELECT id FROM mv_repair_order WHERE status IN ('pending','processing')
          AND submit_time < DATE_SUB(NOW(), INTERVAL #{hours} HOUR) ORDER BY id
        """)
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    List<Long> overdueRepairIds(@Param("hours") int hours);

    /** 主键点锁当前读：候选可能已完成、删除或不再超期，必须在锁内重新判断。 */
    @Select("""
        SELECT id, repair_no AS repairNo, repair_type AS type, content, reporter, phone,
          DATE_FORMAT(submit_time,'%Y-%m-%d %H:%i') AS submitTime, status,
          handler_name AS handler, progress, revision
        FROM mv_repair_order FORCE INDEX (PRIMARY)
        WHERE id=#{id} AND status IN ('pending','processing')
          AND submit_time < DATE_SUB(NOW(), INTERVAL #{hours} HOUR) FOR UPDATE
        """)
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    RepairItem lockOverdueRepair(@Param("id") long id, @Param("hours") int hours);

    @Update("UPDATE mv_repair_order SET status='timeout',revision=revision+1 WHERE id=#{id} AND status IN ('pending','processing')")
    int markRepairTimeout(@Param("id") long id);
}

package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairStatusCount;
import java.util.List;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区维修工单及幂等提交查询。
 */
public interface RepairQueries {

    /**
     * 分页查询维修工单列表。
     * @param keyword 关键词（工单编号、内容、报修人）
     * @param status 工单状态
     * @param type 维修类型
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 维修工单列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  repair_no AS repairNo,",
        "  repair_type AS type,",
        "  content,",
        "  reporter,",
        "  phone,",
        "  DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,",
        "  status,",
        "  handler_name AS handler,",
        "  progress, revision",
        "FROM mv_repair_order",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (repair_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%')",
        "      OR reporter LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND repair_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY submit_time DESC, id DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<RepairItem> listRepairs(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计维修工单数量。
     * @param keyword 关键词（工单编号、内容、报修人）
     * @param status 工单状态
     * @param type 维修类型
     * @return 符合条件的工单数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_repair_order",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (repair_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%')",
        "      OR reporter LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND repair_type = #{type}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countRepairsByFilter(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    /**
     * 根据ID获取维修工单详情。
     * @param id 工单ID
     * @return 维修工单信息
     */
    @Select("""
        SELECT
          id,
          repair_no AS repairNo,
          repair_type AS type,
          content,
          reporter,
          phone,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          handler_name AS handler,
          progress, revision
        FROM mv_repair_order
        WHERE id = #{id}
        """)
    RepairItem getRepair(@Param("id") long id);

    @Select("""
        SELECT
          id,
          repair_no AS repairNo,
          repair_type AS type,
          content,
          reporter,
          phone,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          handler_name AS handler,
          progress, revision
        FROM mv_repair_order
        WHERE id = #{id} FOR UPDATE
        """)
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    RepairItem lockRepair(@Param("id") long id);

    /**
     * 插入维修工单记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_repair_order (
          id, repair_no, repair_type, content, reporter, phone, submit_time, status, handler_name, progress, enterprise_name, enterprise_id, received_at
        ) VALUES (
          #{id}, #{repairNo}, #{type}, #{content}, #{reporter}, #{phone}, #{submitTime}, #{status}, #{handler}, #{progress}, #{enterpriseName}, #{enterpriseId}, CURRENT_TIMESTAMP(6)
        )
        """)
    int insertRepair(
        @Param("id") long id,
        @Param("repairNo") String repairNo,
        @Param("type") String type,
        @Param("content") String content,
        @Param("reporter") String reporter,
        @Param("phone") String phone,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("handler") String handler,
        @Param("progress") int progress,
        @Param("enterpriseName") String enterpriseName,
        @Param("enterpriseId") Long enterpriseId
    );

    /**
     * 更新维修工单信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_repair_order
        SET repair_type = #{type},
            content = #{content},
            reporter = #{reporter},
            phone = #{phone},
            submit_time = #{submitTime},
            first_processed_at = CASE WHEN #{status} = 'processing' AND status <> 'processing'
                THEN COALESCE(first_processed_at, CURRENT_TIMESTAMP(6)) ELSE first_processed_at END,
            completed_at = CASE WHEN #{status} = 'completed' AND status <> 'completed'
                THEN COALESCE(completed_at, CURRENT_TIMESTAMP(6)) ELSE completed_at END,
            status = #{status},
            handler_name = #{handler},
            progress = #{progress},
            revision = revision + 1
        WHERE id = #{id}
        """)
    int updateRepair(
        @Param("id") long id,
        @Param("type") String type,
        @Param("content") String content,
        @Param("reporter") String reporter,
        @Param("phone") String phone,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("handler") String handler,
        @Param("progress") int progress
    );

    /**
     * 删除维修工单记录。
     * @param id 工单ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_repair_order WHERE id = #{id}")
    int deleteRepair(@Param("id") long id);

    /**
     * 按状态统计维修工单数量。
     * @return 各状态工单数量列表
     */
    @Select("""
        SELECT
          status,
          COUNT(*) AS count
        FROM mv_repair_order
        GROUP BY status
        """)
    List<RepairStatusCount> countRepairsByStatus();

    /**
     * 统计处理中维修工单的平均进度。
     * @return 平均进度（0-100），无处理中工单时返回 null
     */
    @Select("SELECT AVG(progress) FROM mv_repair_order WHERE status = 'processing'")
    Double avgProcessingRepairProgress();

    record RepairSubmission(String requestHash, String responseJson) {}

    @Update("UPDATE mv_repair_order SET owner_user_id = #{ownerId} WHERE id = #{id}")
    int setRepairOwner(@Param("id") long id, @Param("ownerId") long ownerId);

    // FOR UPDATE：提交路径先锁账号再查凭证，必须用锁定读绕开 REPEATABLE READ 快照，
    // 否则并发重试在对方提交后仍读到空快照，导致凭证 INSERT 撞主键。
    @Select("SELECT request_hash AS requestHash,response_json AS responseJson FROM mv_repair_submission WHERE user_type=#{scope} AND user_id=#{userId} AND request_id=#{requestId} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    RepairSubmission repairSubmission(@Param("scope") String scope,@Param("userId") long userId,@Param("requestId") String requestId);

    @Insert("INSERT INTO mv_repair_submission(user_type,user_id,request_id,request_hash,response_json) VALUES(#{scope},#{userId},#{requestId},#{hash},#{response})")
    int saveRepairSubmission(@Param("scope") String scope,@Param("userId") long userId,@Param("requestId") String requestId,
        @Param("hash") String hash,@Param("response") String response);
}

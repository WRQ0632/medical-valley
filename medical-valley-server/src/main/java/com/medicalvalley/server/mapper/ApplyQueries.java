package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.apply.ApplyEnterpriseProfile;
import com.medicalvalley.server.modules.apply.ApplyItem;
import java.util.List;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区申请与归属锁定查询。
 */
public interface ApplyQueries {

    /**
     * 插入申请记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_apply_record (
          id, apply_no, enterprise_name, enterprise_id, contact_name, contact_phone,
          industry, scale, address, description, apply_date, submit_time, status, reason
        ) VALUES (
          #{id}, #{applyNo}, #{name}, #{enterpriseId}, #{contact}, #{phone},
          #{industry}, #{scale}, #{address}, #{description}, #{applyDate}, NOW(), #{status}, #{reason}
        )
        """)
    int insertApply(
        @Param("id") long id,
        @Param("applyNo") String applyNo,
        @Param("name") String name,
        @Param("enterpriseId") Long enterpriseId,
        @Param("contact") String contact,
        @Param("phone") String phone,
        @Param("industry") String industry,
        @Param("scale") String scale,
        @Param("address") String address,
        @Param("description") String description,
        @Param("applyDate") String applyDate,
        @Param("status") String status,
        @Param("reason") String reason
    );

    /**
     * 回写申请记录关联的企业ID（审批通过建档后调用）。
     * @param id 申请ID
     * @param enterpriseId 企业ID
     * @return 更新行数
     */
    @Update("UPDATE mv_apply_record SET enterprise_id = #{enterpriseId} WHERE id = #{id}")
    int updateApplyEnterpriseId(@Param("id") long id, @Param("enterpriseId") long enterpriseId);

    /**
     * 查询申请单中的企业资料字段（行业、规模），用于审批通过时自动建档。
     * @param id 申请ID
     * @return 企业资料（行业、规模），申请不存在时返回 null
     */
    @Select("""
        SELECT
          industry,
          scale
        FROM mv_apply_record
        WHERE id = #{id}
        """)
    ApplyEnterpriseProfile getApplyEnterpriseProfile(@Param("id") long id);

    /**
     * 更新申请记录。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_apply_record
        SET enterprise_name = #{name},
            contact_name = #{contact},
            contact_phone = #{phone},
            apply_date = #{applyDate},
            status = #{status},
            reason = #{reason}
        WHERE id = #{id}
        """)
    int updateApply(
        @Param("id") long id,
        @Param("name") String name,
        @Param("contact") String contact,
        @Param("phone") String phone,
        @Param("applyDate") String applyDate,
        @Param("status") String status,
        @Param("reason") String reason
    );

    /**
     * 删除申请记录。
     * @param id 申请ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_apply_record WHERE id = #{id}")
    int deleteApply(@Param("id") long id);

    /**
     * 分页查询申请列表。
     * @param status 申请状态筛选
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 申请列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  apply_no AS applyNo,",
        "  enterprise_name AS name,",
        "  contact_name AS contact,",
        "  contact_phone AS phone,",
        "  DATE_FORMAT(apply_date, '%Y-%m-%d') AS applyDate,",
        "  status,",
        "  reason",
        "FROM mv_apply_record",
        "<where>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "ORDER BY apply_date DESC, id DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<ApplyItem> listApplies(@Param("status") String status,
                                @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计申请数量。
     * @param status 申请状态筛选
     * @return 符合条件的申请数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_apply_record",
        "<where>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countAppliesByFilter(@Param("status") String status);

    /**
     * 根据ID获取申请详情。
     * @param id 申请ID
     * @return 申请信息
     */
    @Select("""
        SELECT
          id,
          apply_no AS applyNo,
          enterprise_name AS name,
          contact_name AS contact,
          contact_phone AS phone,
          DATE_FORMAT(apply_date, '%Y-%m-%d') AS applyDate,
          status,
          reason
        FROM mv_apply_record
        WHERE id = #{id}
        """)
    ApplyItem getApply(@Param("id") long id);

    @Select("SELECT enterprise_id FROM mv_apply_record WHERE id = #{id}")
    Long getApplyEnterpriseId(long id);

    @Update("UPDATE mv_apply_record SET owner_user_id = #{ownerId}, enterprise_id = NULL WHERE id = #{id}")
    int setApplyOwner(@Param("id") long id, @Param("ownerId") long ownerId);

    @Select("SELECT enterprise_name AS name, enterprise_id AS enterpriseId, status FROM mv_apply_record WHERE id = #{id} FOR UPDATE")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    LockedApply lockApply(long id);

    @Select("SELECT owner_user_id FROM mv_apply_record WHERE id = #{id}")
    Long getApplyOwner(long id);

    record LockedApply(String name, Long enterpriseId, String status) {}
}

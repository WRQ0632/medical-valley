package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.enterprise.EnterpriseIndustryCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseScaleCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseStatusCount;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 园区企业目录查询。
 */
public interface EnterpriseQueries {

    /**
     * 统计指定名称的企业数量（排除指定ID）。
     * @param name 企业名称
     * @param excludeId 排除的企业ID
     * @return 企业数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_enterprise
        WHERE name = #{name}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countEnterpriseByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    /**
     * 插入企业记录。
     * @param enterpriseItem 企业信息
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_enterprise (
          id, name, industry, scale_label, scale_value, contact_name, contact_phone, status, entry_date
        ) VALUES (
          #{id}, #{name}, #{industry}, #{scale}, #{scaleValue}, #{contact}, #{phone}, #{status}, #{entryDate}
        )
        """)
    int insertEnterprise(EnterpriseItem enterpriseItem);

    /**
     * 更新企业信息。
     * @param enterpriseItem 企业信息
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_enterprise
        SET name = #{name},
            industry = #{industry},
            scale_label = #{scale},
            scale_value = #{scaleValue},
            contact_name = #{contact},
            contact_phone = #{phone},
            status = #{status},
            entry_date = #{entryDate}
        WHERE id = #{id}
        """)
    int updateEnterprise(EnterpriseItem enterpriseItem);

    /**
     * 删除企业记录。
     * @param id 企业ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_enterprise WHERE id = #{id}")
    int deleteEnterprise(@Param("id") long id);

    /**
     * 统计指定编号的场地数量（排除指定ID）。
     * @param code 场地编号
     * @param excludeId 排除的场地ID
     * @return 场地数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_space
        WHERE code = #{code}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countSpaceByCode(@Param("code") String code, @Param("excludeId") Long excludeId);

    /**
     * 统计企业关联的合同数量。
     * @param enterpriseId 企业ID
     * @return 合同数量
     */
    @Select("SELECT COUNT(*) FROM mv_contract WHERE enterprise_id = #{enterpriseId}")
    int countContractsByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    /**
     * 统计企业关联的场地数量。
     * @param enterpriseId 企业ID
     * @return 场地数量
     */
    @Select("SELECT COUNT(*) FROM mv_space WHERE enterprise_id = #{enterpriseId}")
    int countSpacesByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    /**
     * 统计企业关联的车位数量。
     * @param enterpriseId 企业ID
     * @return 车位数量
     */
    @Select("SELECT COUNT(*) FROM mv_parking_space WHERE enterprise_id = #{enterpriseId}")
    int countParkingByEnterpriseId(@Param("enterpriseId") long enterpriseId);

    /**
     * 统计指定合同编号的数量（排除指定ID）。
     * @param contractNo 合同编号
     * @param excludeId 排除的合同ID
     * @return 合同数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_contract
        WHERE contract_no = #{contractNo}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countContractByNo(@Param("contractNo") String contractNo, @Param("excludeId") Long excludeId);

    /**
     * 根据企业名称查询企业ID。
     * @param name 企业名称
     * @return 企业ID，不存在时返回 null
     */
    @Select("SELECT id FROM mv_enterprise WHERE name = #{name} LIMIT 1")
    Long findEnterpriseIdByName(@Param("name") String name);

    /**
     * 根据ID查询企业名称。
     * @param id 企业ID
     * @return 企业名称
     */
    @Select("SELECT name FROM mv_enterprise WHERE id = #{id}")
    String findEnterpriseNameById(@Param("id") long id);

    /**
     * 分页查询企业列表。
     * @param keyword 关键词（名称、联系人、电话）
     * @param status 企业状态
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 企业列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  name,",
        "  industry,",
        "  scale_label AS scale,",
        "  scale_value AS scaleValue,",
        "  contact_name AS contact,",
        "  contact_phone AS phone,",
        "  status,",
        "  DATE_FORMAT(entry_date, '%Y-%m-%d') AS entryDate",
        "FROM mv_enterprise",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "ORDER BY id",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<EnterpriseItem> listEnterprises(@Param("keyword") String keyword, @Param("status") String status,
                                          @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计企业数量。
     * @param keyword 关键词
     * @param status 企业状态
     * @return 符合条件的企业数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_enterprise",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR contact_phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countEnterprisesByFilter(@Param("keyword") String keyword, @Param("status") String status);

    /**
     * 按行业统计企业数量（企业行业分布图表）。
     * @return 各行业企业数量列表
     */
    @Select("""
        SELECT
          industry,
          COUNT(*) AS count
        FROM mv_enterprise
        GROUP BY industry
        ORDER BY count DESC, industry
        """)
    List<EnterpriseIndustryCount> countEnterprisesByIndustry();

    /**
     * 按规模统计企业数量（企业规模分布图表）。
     * @return 各规模企业数量列表（按规模级别升序）
     */
    @Select("""
        SELECT
          scale_label AS scale,
          COUNT(*) AS count
        FROM mv_enterprise
        GROUP BY scale_label, scale_value
        ORDER BY scale_value
        """)
    List<EnterpriseScaleCount> countEnterprisesByScale();

    /**
     * 按状态统计企业数量（企业页统计卡片全量聚合，不受列表分页影响）。
     * @return 各状态企业数量列表
     */
    @Select("""
        SELECT
          status,
          COUNT(*) AS count
        FROM mv_enterprise
        GROUP BY status
        ORDER BY status
        """)
    List<EnterpriseStatusCount> countEnterprisesByStatus();

    /**
     * 根据ID获取企业详情。
     * @param id 企业ID
     * @return 企业信息
     */
    @Select("""
        SELECT
          id,
          name,
          industry,
          scale_label AS scale,
          scale_value AS scaleValue,
          contact_name AS contact,
          contact_phone AS phone,
          status,
          DATE_FORMAT(entry_date, '%Y-%m-%d') AS entryDate
        FROM mv_enterprise
        WHERE id = #{id}
        """)
    EnterpriseItem getEnterprise(@Param("id") long id);
}

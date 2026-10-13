package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.admin.AdminDepartmentCount;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminRoleCount;
import com.medicalvalley.server.modules.apply.ApplyEnterpriseProfile;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractMonthlyAmount;
import com.medicalvalley.server.modules.enterprise.EnterpriseIndustryCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseScaleCount;
import com.medicalvalley.server.modules.enterprise.EnterpriseStatusCount;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackTypeProcessTime;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairStatusCount;
import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import com.medicalvalley.server.modules.space.SpaceItem;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * MyBatis数据库查询映射接口。
 * 提供园区管理系统各业务模块的数据库CRUD操作，
 * 包括企业管理、场地管理、合同管理、申请管理、车位管理、维修管理、公告管理、管理员管理、反馈管理等功能。
 */
@Mapper
public interface ParkQueryMapper {

    // ==================== 健康检查相关 ====================

    /**
     * 轻量探活查询，验证数据库连通性（不访问任何业务表）。
     * @return 固定返回 1
     */
    @Select("SELECT 1")
    int ping();

    // ==================== ID生成相关 ====================

    /**
     * 递增指定名称的ID序列。
     * 通过行锁 + LAST_INSERT_ID 保证并发安全（需在事务内与 currentIdSequence 配合调用）。
     * @param name 序列名称
     * @return 影响行数
     */
    @Insert("""
        INSERT INTO mv_id_generator (name, value)
        VALUES (#{name}, LAST_INSERT_ID(1))
        ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)
        """)
    int bumpIdSequence(@Param("name") String name);

    /**
     * 读取当前连接最近一次生成的序列值。
     * @return 当前序列值
     */
    @Select("SELECT LAST_INSERT_ID()")
    long currentIdSequence();

    /**
     * 获取指定名称的下一个序列值。
     * @param name 序列名称
     * @return 下一个序列值
     */
    private long nextSequence(String name) {
        bumpIdSequence(name);
        return currentIdSequence();
    }

    /**
     * 获取下一个公告ID。
     * @return 下一个可用的公告ID
     */
    default long nextNoticeId() {
        return nextSequence("notice");
    }

    /**
     * 获取下一个管理员用户ID。
     * @return 下一个可用的管理员ID
     */
    default long nextAdminId() {
        return nextSequence("admin");
    }

    /**
     * 获取下一个反馈序列号。
     * @return 下一个可用的反馈序列号
     */
    default long nextFeedbackSequence() {
        return nextSequence("feedback");
    }

    /**
     * 获取下一个申请记录ID。
     * @return 下一个可用的申请ID
     */
    default long nextApplyId() {
        return nextSequence("apply");
    }

    /**
     * 获取下一个维修工单ID。
     * @return 下一个可用的维修工单ID
     */
    default long nextRepairId() {
        return nextSequence("repair");
    }

    /**
     * 获取下一个场地ID。
     * @return 下一个可用的场地ID
     */
    default long nextSpaceId() {
        return nextSequence("space");
    }

    /**
     * 获取下一个企业ID。
     * @return 下一个可用的企业ID
     */
    default long nextEnterpriseId() {
        return nextSequence("enterprise");
    }

    // ==================== 管理员认证相关 ====================

    /**
     * 根据账号锁定查询管理员认证信息（FOR UPDATE）。
     * 登录与改密共用同一把行锁，串行化密码校验/会话签发与改密撤销。
     * @param account 管理员账号
     * @return 管理员认证记录
     */
    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          name,
          role_code AS role,
          department,
          status
        FROM mv_admin_user
        WHERE account = #{account}
        LIMIT 1
        FOR UPDATE
        """)
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    AdminAuthRecord lockAdminAuthByAccount(@Param("account") String account);

    /**
     * 更新管理员最后登录时间。
     * @param id 管理员ID
     * @return 更新行数
     */
    @Update("UPDATE mv_admin_user SET last_login = NOW() WHERE id = #{id}")
    int updateAdminLastLogin(@Param("id") long id);

    /**
     * 统计指定账号的管理员数量（排除指定ID）。
     * @param account 账号
     * @param excludeId 排除的管理员ID
     * @return 管理员数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_admin_user
        WHERE account = #{account}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countAdminByAccount(@Param("account") String account, @Param("excludeId") Long excludeId);

    // ==================== 企业管理相关 ====================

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
     * 获取下一个合同ID。
     * @return 下一个可用的合同ID
     */
    default long nextContractId() {
        return nextSequence("contract");
    }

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

    // ==================== 合同管理相关 ====================

    /**
     * 插入合同记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_contract (
          id, contract_no, enterprise_id, enterprise_name, contract_type, signing_date, expire_date, status, amount
        ) VALUES (
          #{id}, #{contractNo}, #{enterpriseId}, #{enterpriseName}, #{contractType}, #{signingDate}, #{expireDate}, #{status}, #{amount}
        )
        """)
    int insertContract(
        @Param("id") long id,
        @Param("contractNo") String contractNo,
        @Param("enterpriseId") long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("contractType") String contractType,
        @Param("signingDate") String signingDate,
        @Param("expireDate") String expireDate,
        @Param("status") String status,
        @Param("amount") int amount
    );

    /**
     * 更新合同信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_contract
        SET contract_no = #{contractNo},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName},
            contract_type = #{contractType},
            signing_date = #{signingDate},
            expire_date = #{expireDate},
            status = #{status},
            amount = #{amount}
        WHERE id = #{id}
        """)
    int updateContract(
        @Param("id") long id,
        @Param("contractNo") String contractNo,
        @Param("enterpriseId") long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("contractType") String contractType,
        @Param("signingDate") String signingDate,
        @Param("expireDate") String expireDate,
        @Param("status") String status,
        @Param("amount") int amount
    );

    /**
     * 删除合同记录。
     * @param id 合同ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_contract WHERE id = #{id}")
    int deleteContract(@Param("id") long id);

    /**
     * 查询自当前月起向前 monthsBack 个月以来的合同金额月度汇总。
     * 仅返回有合同签订的月份，无数据月份由服务层补零。
     * @param monthsBack 向前回溯的月数（0 表示仅当月）
     * @return 每月合同金额合计列表（按月份升序）
     */
    @Select("""
        SELECT
          DATE_FORMAT(signing_date, '%Y-%m') AS month,
          SUM(amount) AS amount
        FROM mv_contract
        WHERE signing_date >= DATE_FORMAT(DATE_SUB(CURDATE(), INTERVAL #{monthsBack} MONTH), '%Y-%m-01')
        GROUP BY DATE_FORMAT(signing_date, '%Y-%m')
        ORDER BY month
        """)
    List<ContractMonthlyAmount> listContractAmountSinceMonths(@Param("monthsBack") int monthsBack);

    /**
     * 查询未来指定天数内即将到期的合同（未过期且到期日落在范围内）。
     * @param days 未来天数
     * @param limit 最大返回条数
     * @return 即将到期合同列表（按到期日期升序）
     */
    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_id AS enterpriseId,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE status <> 'expired'
          AND expire_date >= CURDATE()
          AND expire_date <= DATE_ADD(CURDATE(), INTERVAL #{days} DAY)
        ORDER BY expire_date ASC, id DESC
        LIMIT #{limit}
        """)
    List<ContractItem> listExpiringContracts(@Param("days") int days, @Param("limit") int limit);

    /**
     * 统计未来指定天数内即将到期的合同数量。
     * @param days 未来天数
     * @return 即将到期合同数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_contract
        WHERE status <> 'expired'
          AND expire_date >= CURDATE()
          AND expire_date <= DATE_ADD(CURDATE(), INTERVAL #{days} DAY)
        """)
    long countExpiringContractsWithin(@Param("days") int days);

    // ==================== 申请管理相关 ====================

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

    // ==================== Dashboard统计查询相关 ====================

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

    // ==================== 企业列表查询相关 ====================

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

    // ==================== 场地管理相关 ====================

    /**
     * 分页查询场地列表。
     * @param building 楼栋筛选
     * @param keyword 关键词（名称、位置、编号）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 场地列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  code,",
        "  name,",
        "  location,",
        "  building,",
        "  floor_no AS floor,",
        "  area,",
        "  capacity,",
        "  status,",
        "  enterprise_id AS enterpriseId,",
        "  enterprise_name AS enterprise",
        "FROM mv_space",
        "<where>",
        "  <if test='building != null and building != \"\" and building != \"all\"'>",
        "    AND building = #{building}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR location LIKE CONCAT('%', #{keyword}, '%')",
        "      OR code LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "ORDER BY building, floor_no, code",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<SpaceItem> listSpaces(@Param("building") String building, @Param("keyword") String keyword,
                               @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计场地数量。
     * @param building 楼栋筛选
     * @param keyword 关键词（名称、位置、编号）
     * @return 符合条件的场地数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_space",
        "<where>",
        "  <if test='building != null and building != \"\" and building != \"all\"'>",
        "    AND building = #{building}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR location LIKE CONCAT('%', #{keyword}, '%')",
        "      OR code LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countSpacesByFilter(@Param("building") String building, @Param("keyword") String keyword);

    /**
     * 根据ID获取场地详情。
     * @param id 场地ID
     * @return 场地信息
     */
    @Select("""
        SELECT
          id,
          code,
          name,
          location,
          building,
          floor_no AS floor,
          area,
          capacity,
          status,
          enterprise_id AS enterpriseId,
          enterprise_name AS enterprise
        FROM mv_space
        WHERE id = #{id}
        """)
    SpaceItem getSpace(@Param("id") long id);

    /**
     * 插入场地记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_space (
          id, code, name, location, building, floor_no, area, capacity, status, enterprise_id, enterprise_name
        ) VALUES (
          #{id}, #{code}, #{name}, #{location}, #{building}, #{floor}, #{area}, #{capacity}, #{status}, #{enterpriseId}, #{enterpriseName}
        )
        """)
    int insertSpace(
        @Param("id") long id,
        @Param("code") String code,
        @Param("name") String name,
        @Param("location") String location,
        @Param("building") String building,
        @Param("floor") int floor,
        @Param("area") int area,
        @Param("capacity") int capacity,
        @Param("status") String status,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName
    );

    @Update("""
        UPDATE mv_space
        SET code = #{code},
            name = #{name},
            location = #{location},
            building = #{building},
            floor_no = #{floor},
            area = #{area},
            capacity = #{capacity},
            status = #{status},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName}
        WHERE id = #{id}
        """)
    int updateSpace(
        @Param("id") long id,
        @Param("code") String code,
        @Param("name") String name,
        @Param("location") String location,
        @Param("building") String building,
        @Param("floor") int floor,
        @Param("area") int area,
        @Param("capacity") int capacity,
        @Param("status") String status,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName
    );

    @Delete("DELETE FROM mv_space WHERE id = #{id}")
    int deleteSpace(@Param("id") long id);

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

    // ==================== 合同列表查询相关 ====================

    /**
     * 分页查询合同列表。
     * @param keyword 关键词（合同编号、企业名称）
     * @param status 合同状态
     * @param type 合同类型
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 合同列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  contract_no AS contractNo,",
        "  enterprise_id AS enterpriseId,",
        "  enterprise_name AS enterpriseName,",
        "  contract_type AS contractType,",
        "  DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,",
        "  DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,",
        "  status,",
        "  amount",
        "FROM mv_contract",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (contract_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR enterprise_name LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND contract_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY expire_date ASC, id DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<ContractItem> listContracts(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计合同数量。
     * @param keyword 关键词（合同编号、企业名称）
     * @param status 合同状态
     * @param type 合同类型
     * @return 符合条件的合同数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_contract",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (contract_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR enterprise_name LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND contract_type = #{type}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countContractsByFilter(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    /**
     * 根据ID获取合同详情。
     * @param id 合同ID
     * @return 合同信息
     */
    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_id AS enterpriseId,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE id = #{id}
        """)
    ContractItem getContract(@Param("id") long id);

    // ==================== 车位管理相关 ====================

    /**
     * 分页查询车位列表。
     * @param area 区域筛选
     * @param keyword 关键词（车位编号、车牌号、车主姓名）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 车位列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  space_no AS spaceNo,",
        "  location,",
        "  IFNULL(plate_no, '-') AS plate,",
        "  enterprise_id AS enterpriseId,",
        "  IFNULL(enterprise_name, '-') AS enterprise,",
        "  IFNULL(owner_name, '-') AS ownerName,",
        "  status,",
        "  IFNULL(DATE_FORMAT(entry_time, '%Y-%m-%d %H:%i:%s'), '-') AS entryTime",
        "FROM mv_parking_space",
        "<where>",
        "  <if test='area != null and area != \"\" and area != \"all\"'>",
        "    AND area_code = #{area}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (space_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(plate_no, '') LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(owner_name, '') LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "ORDER BY area_code, space_no",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<ParkingSpaceItem> listParking(@Param("area") String area, @Param("keyword") String keyword,
                                       @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计车位数量。
     * @param area 区域筛选
     * @param keyword 关键词（车位编号、车牌号、车主姓名）
     * @return 符合条件的车位数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_parking_space",
        "<where>",
        "  <if test='area != null and area != \"\" and area != \"all\"'>",
        "    AND area_code = #{area}",
        "  </if>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (space_no LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(plate_no, '') LIKE CONCAT('%', #{keyword}, '%')",
        "      OR IFNULL(owner_name, '') LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countParkingByFilter(@Param("area") String area, @Param("keyword") String keyword);

    /**
     * 根据ID获取车位详情。
     * @param id 车位ID
     * @return 车位信息
     */
    @Select("""
        SELECT
          id,
          space_no AS spaceNo,
          location,
          IFNULL(plate_no, '-') AS plate,
          enterprise_id AS enterpriseId,
          IFNULL(enterprise_name, '-') AS enterprise,
          IFNULL(owner_name, '-') AS ownerName,
          status,
          IFNULL(DATE_FORMAT(entry_time, '%Y-%m-%d %H:%i:%s'), '-') AS entryTime
        FROM mv_parking_space
        WHERE id = #{id}
        """)
    ParkingSpaceItem getParking(@Param("id") long id);

    /**
     * 获取下一个车位ID。
     * @return 下一个可用的车位ID
     */
    default long nextParkingId() {
        return nextSequence("parking");
    }

    /**
     * 统计指定车位编号的数量（排除指定ID）。
     * @param spaceNo 车位编号
     * @param excludeId 排除的车位ID
     * @return 车位数量
     */
    @Select("""
        SELECT COUNT(*) FROM mv_parking_space
        WHERE space_no = #{spaceNo}
          AND (#{excludeId} IS NULL OR id <> #{excludeId})
        """)
    int countParkingBySpaceNo(@Param("spaceNo") String spaceNo, @Param("excludeId") Long excludeId);

    /**
     * 插入车位记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_parking_space (
          id, space_no, location, area_code, plate_no, enterprise_id, enterprise_name, owner_name, status
        ) VALUES (
          #{id}, #{spaceNo}, #{location}, #{areaCode}, #{plateNo}, #{enterpriseId}, #{enterpriseName}, #{ownerName}, #{status}
        )
        """)
    int insertParking(
        @Param("id") long id,
        @Param("spaceNo") String spaceNo,
        @Param("location") String location,
        @Param("areaCode") String areaCode,
        @Param("plateNo") String plateNo,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("ownerName") String ownerName,
        @Param("status") String status
    );

    /**
     * 更新车位信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_parking_space
        SET space_no = #{spaceNo},
            location = #{location},
            area_code = #{areaCode},
            plate_no = #{plateNo},
            enterprise_id = #{enterpriseId},
            enterprise_name = #{enterpriseName},
            owner_name = #{ownerName},
            status = #{status}
        WHERE id = #{id}
        """)
    int updateParking(
        @Param("id") long id,
        @Param("spaceNo") String spaceNo,
        @Param("location") String location,
        @Param("areaCode") String areaCode,
        @Param("plateNo") String plateNo,
        @Param("enterpriseId") Long enterpriseId,
        @Param("enterpriseName") String enterpriseName,
        @Param("ownerName") String ownerName,
        @Param("status") String status
    );

    /**
     * 删除车位记录。
     * @param id 车位ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_parking_space WHERE id = #{id}")
    int deleteParking(@Param("id") long id);

    // ==================== 维修管理相关 ====================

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
          id, repair_no, repair_type, content, reporter, phone, submit_time, status, handler_name, progress, enterprise_name, enterprise_id
        ) VALUES (
          #{id}, #{repairNo}, #{type}, #{content}, #{reporter}, #{phone}, #{submitTime}, #{status}, #{handler}, #{progress}, #{enterpriseName}, #{enterpriseId}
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

    // ==================== 公告管理相关 ====================

    /**
     * 插入公告记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_notice (
          id, title, notice_type, content, status, publish_time, publish_date, publisher, views
        ) VALUES (
          #{id}, #{title}, #{type}, #{content}, #{status}, #{publishTime}, #{publishDate}, #{publisher}, #{views}
        )
        """)
    int insertNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    /**
     * 更新公告信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_notice
        SET title = #{title},
            notice_type = #{type},
            content = #{content},
            status = #{status},
            publish_time = #{publishTime},
            publish_date = #{publishDate},
            publisher = #{publisher},
            views = #{views}
        WHERE id = #{id}
        """)
    int updateNotice(
        @Param("id") long id,
        @Param("title") String title,
        @Param("type") String type,
        @Param("content") String content,
        @Param("status") String status,
        @Param("publishTime") String publishTime,
        @Param("publishDate") String publishDate,
        @Param("publisher") String publisher,
        @Param("views") int views
    );

    /**
     * 删除公告记录。
     * @param id 公告ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_notice WHERE id = #{id}")
    int deleteNotice(@Param("id") long id);

    /**
     * 分页查询公告列表。
     * status 为空时仅返回已发布公告（供通知铃铛等默认视图）；
     * status 为 all 时不过滤（管理端可见草稿/已下线）；其余值精确过滤。
     * @param range 时间范围筛选（week-本周、month-本月、older-更早）
     * @param keyword 关键词（标题、内容）
     * @param status 状态筛选（空-仅已发布、all-全部、其余-精确匹配）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 公告列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  title,",
        "  notice_type AS type,",
        "  content,",
        "  status,",
        "  DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,",
        "  DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,",
        "  publisher,",
        "  views",
        "FROM mv_notice",
        "<where>",
        "  <if test='status == null or status == \"\"'>",
        "    AND status = 'published'",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='keyword != null and keyword != &quot;&quot;'>",
        "    AND (LOCATE(#{keyword}, title) &gt; 0 OR LOCATE(#{keyword}, content) &gt; 0)",
        "  </if>",
        "  <if test='range == \"week\"'>",
        "    AND publish_date &gt;= DATE_SUB(CURDATE(), INTERVAL 7 DAY)",
        "  </if>",
        "  <if test='range == \"month\"'>",
        "    AND publish_date &gt;= DATE_FORMAT(CURDATE(), '%Y-%m-01')",
        "  </if>",
        "  <if test='range == \"older\"'>",
        "    AND publish_date &lt; DATE_SUB(CURDATE(), INTERVAL 1 MONTH)",
        "  </if>",
        "</where>",
        "ORDER BY publish_date DESC, id DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<NoticeItem> listNotices(@Param("range") String range, @Param("keyword") String keyword,
                                 @Param("status") String status,
                                 @Param("offset") int offset, @Param("pageSize") int pageSize);

    /**
     * 根据筛选条件统计公告数量。
     * status 语义同 listNotices：空-仅已发布，all-全部，其余-精确匹配。
     * @param range 时间范围筛选（week-本周、month-本月、older-更早）
     * @param keyword 关键词（标题、内容）
     * @param status 状态筛选
     * @return 符合条件的公告数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_notice",
        "<where>",
        "  <if test='status == null or status == \"\"'>",
        "    AND status = 'published'",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='keyword != null and keyword != &quot;&quot;'>",
        "    AND (LOCATE(#{keyword}, title) &gt; 0 OR LOCATE(#{keyword}, content) &gt; 0)",
        "  </if>",
        "  <if test='range == \"week\"'>",
        "    AND publish_date &gt;= DATE_SUB(CURDATE(), INTERVAL 7 DAY)",
        "  </if>",
        "  <if test='range == \"month\"'>",
        "    AND publish_date &gt;= DATE_FORMAT(CURDATE(), '%Y-%m-01')",
        "  </if>",
        "  <if test='range == \"older\"'>",
        "    AND publish_date &lt; DATE_SUB(CURDATE(), INTERVAL 1 MONTH)",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countNoticesByFilter(@Param("range") String range, @Param("keyword") String keyword,
                              @Param("status") String status);

    /**
     * 根据ID获取公告详情。
     * @param id 公告ID
     * @return 公告信息
     */
    @Select("""
        SELECT
          id,
          title,
          notice_type AS type,
          content,
          status,
          DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,
          DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,
          publisher,
          views
        FROM mv_notice
        WHERE id = #{id}
        """)
    NoticeItem getNotice(@Param("id") long id);

    // ==================== 管理员管理相关 ====================

    /**
     * 分页查询管理员列表。
     * @param keyword 关键词（姓名、账号、电话）
     * @param role 角色筛选
     * @param department 部门筛选
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 管理员列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  account,",
        "  name,",
        "  role_code AS role,",
        "  department,",
        "  phone,",
        "  DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,",
        "  status",
        "FROM mv_admin_user",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR account LIKE CONCAT('%', #{keyword}, '%')",
        "      OR phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='role != null and role != \"\" and role != \"all\"'>",
        "    AND role_code = #{role}",
        "  </if>",
        "  <if test='department != null and department != \"\" and department != \"all\"'>",
        "    AND department = #{department}",
        "  </if>",
        "</where>",
        "ORDER BY id",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<AdminItem> listAdmins(
        @Param("keyword") String keyword,
        @Param("role") String role,
        @Param("department") String department,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计管理员数量。
     * @param keyword 关键词（姓名、账号、电话）
     * @param role 角色筛选
     * @param department 部门筛选
     * @return 符合条件的管理员数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_admin_user",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR account LIKE CONCAT('%', #{keyword}, '%')",
        "      OR phone LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='role != null and role != \"\" and role != \"all\"'>",
        "    AND role_code = #{role}",
        "  </if>",
        "  <if test='department != null and department != \"\" and department != \"all\"'>",
        "    AND department = #{department}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countAdminsByFilter(
        @Param("keyword") String keyword,
        @Param("role") String role,
        @Param("department") String department
    );

    /**
     * 按角色统计管理员数量（角色分布图表）。
     * @return 各角色管理员数量列表
     */
    @Select("""
        SELECT
          role_code AS role,
          COUNT(*) AS count
        FROM mv_admin_user
        GROUP BY role_code
        ORDER BY role_code
        """)
    List<AdminRoleCount> countAdminsByRole();

    /**
     * 按部门统计管理员数量（部门人员分布图表）。
     * @return 各部门管理员数量列表
     */
    @Select("""
        SELECT
          department,
          COUNT(*) AS count
        FROM mv_admin_user
        GROUP BY department
        ORDER BY department
        """)
    List<AdminDepartmentCount> countAdminsByDepartment();

    /**
     * 根据ID获取管理员详情。
     * @param id 管理员ID
     * @return 管理员信息
     */
    @Select("""
        SELECT
          id,
          account,
          name,
          role_code AS role,
          department,
          phone,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
          status
        FROM mv_admin_user
        WHERE id = #{id}
        """)
    AdminItem getAdmin(@Param("id") long id);

    /**
     * 根据ID锁定查询管理员详情（FOR UPDATE）。
     * 在事务起始持锁，串行化管理员信息/密码更新与并发登录。
     * @param id 管理员ID
     * @return 管理员信息
     */
    @Select("""
        SELECT
          id,
          account,
          name,
          role_code AS role,
          department,
          phone,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
          status
        FROM mv_admin_user
        WHERE id = #{id}
        FOR UPDATE
        """)
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    AdminItem lockAdminById(@Param("id") long id);

    /**
     * 插入管理员记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_admin_user (
          id, account, login_password, name, role_code, department, phone, last_login, status
        ) VALUES (
          #{id}, #{account}, #{password}, #{name}, #{role}, #{department}, #{phone}, NOW(), #{status}
        )
        """)
    int insertAdmin(
        @Param("id") long id,
        @Param("account") String account,
        @Param("password") String password,
        @Param("name") String name,
        @Param("role") String role,
        @Param("department") String department,
        @Param("phone") String phone,
        @Param("status") String status
    );

    /**
     * 更新管理员信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_admin_user
        SET account = #{account},
            name = #{name},
            role_code = #{role},
            department = #{department},
            phone = #{phone},
            status = #{status}
        WHERE id = #{id}
        """)
    int updateAdmin(
        @Param("id") long id,
        @Param("account") String account,
        @Param("name") String name,
        @Param("role") String role,
        @Param("department") String department,
        @Param("phone") String phone,
        @Param("status") String status
    );

    /**
     * 更新管理员密码。
     * @param id 管理员ID
     * @param password 加密后的密码
     * @return 更新行数
     */
    @Update("UPDATE mv_admin_user SET login_password = #{password} WHERE id = #{id}")
    int updateAdminPassword(@Param("id") long id, @Param("password") String password);

    /**
     * 统计启用状态的超级管理员数量（FOR UPDATE）。
     * 用于删除/禁用/降级前校验，保证系统至少保留一个可用超级管理员；
     * 锁定读防止并发降级同时通过计数检查。
     * @return 启用中的超级管理员数量
     */
    @Select("SELECT COUNT(*) FROM mv_admin_user WHERE role_code = 'super' AND status = 'enabled' FOR UPDATE")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    int countEnabledSuperAdmins();

    /**
     * 删除管理员记录。
     * @param id 管理员ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_admin_user WHERE id = #{id}")
    int deleteAdmin(@Param("id") long id);

    // ==================== 反馈管理相关 ====================

    /**
     * 分页查询反馈列表。
     * @param keyword 关键词（ID、用户名、内容）
     * @param status 处理状态
     * @param type 反馈类型
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 反馈列表
     */
    @Select({
        "<script>",
        "SELECT",
        "  id,",
        "  user_name AS userName,",
        "  feedback_type AS type,",
        "  content,",
        "  DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,",
        "  status,",
        "  process_time AS processTime",
        "FROM mv_feedback",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (id LIKE CONCAT('%', #{keyword}, '%')",
        "      OR user_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND feedback_type = #{type}",
        "  </if>",
        "</where>",
        "ORDER BY submit_time DESC",
        "LIMIT #{offset}, #{pageSize}",
        "</script>"
    })
    List<FeedbackItem> listFeedbacks(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 根据筛选条件统计反馈数量。
     * @param keyword 关键词（ID、用户名、内容）
     * @param status 处理状态
     * @param type 反馈类型
     * @return 符合条件的反馈数量
     */
    @Select({
        "<script>",
        "SELECT COUNT(*) FROM mv_feedback",
        "<where>",
        "  <if test='keyword != null and keyword != \"\"'>",
        "    AND (id LIKE CONCAT('%', #{keyword}, '%')",
        "      OR user_name LIKE CONCAT('%', #{keyword}, '%')",
        "      OR content LIKE CONCAT('%', #{keyword}, '%'))",
        "  </if>",
        "  <if test='status != null and status != \"\" and status != \"all\"'>",
        "    AND status = #{status}",
        "  </if>",
        "  <if test='type != null and type != \"\" and type != \"all\"'>",
        "    AND feedback_type = #{type}",
        "  </if>",
        "</where>",
        "</script>"
    })
    long countFeedbacksByFilter(
        @Param("keyword") String keyword,
        @Param("status") String status,
        @Param("type") String type
    );

    /**
     * 根据ID获取反馈详情。
     * @param id 反馈ID
     * @return 反馈信息
     */
    @Select("""
        SELECT
          id,
          user_name AS userName,
          feedback_type AS type,
          content,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          process_time AS processTime
        FROM mv_feedback
        WHERE id = #{id}
        """)
    FeedbackItem getFeedback(@Param("id") String id);

    /**
     * 插入反馈记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_feedback (
          id, user_name, enterprise_id, feedback_type, content, submit_time, status, process_time
        ) VALUES (
          #{id}, #{userName}, #{enterpriseId}, #{type}, #{content}, #{submitTime}, #{status}, #{processTime}
        )
        """)
    int insertFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("enterpriseId") Long enterpriseId,
        @Param("type") String type,
        @Param("content") String content,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime
    );

    /**
     * 更新反馈信息。
     * @return 更新行数
     */
    @Update("""
        UPDATE mv_feedback
        SET user_name = #{userName},
            feedback_type = #{type},
            content = #{content},
            submit_time = #{submitTime},
            status = #{status},
            process_time = #{processTime}
        WHERE id = #{id}
        """)
    int updateFeedback(
        @Param("id") String id,
        @Param("userName") String userName,
        @Param("type") String type,
        @Param("content") String content,
        @Param("submitTime") String submitTime,
        @Param("status") String status,
        @Param("processTime") Integer processTime
    );

    /**
     * 删除反馈记录。
     * @param id 反馈ID
     * @return 删除行数
     */
    @Delete("DELETE FROM mv_feedback WHERE id = #{id}")
    int deleteFeedback(@Param("id") String id);

    /**
     * 按反馈类型统计平均处理时长。
     * 仅统计已填写处理时长（process_time > 0）的反馈。
     * @return 各类型平均处理时长列表（单位：小时）
     */
    @Select("""
        SELECT
          feedback_type AS type,
          AVG(process_time) AS avgProcessTime
        FROM mv_feedback
        WHERE process_time IS NOT NULL AND process_time > 0
        GROUP BY feedback_type
        ORDER BY feedback_type
        """)
    List<FeedbackTypeProcessTime> listAvgProcessTimeByType();

    /**
     * 统计全部反馈的平均处理时长。
     * 仅统计已填写处理时长（process_time > 0）的反馈。
     * @return 平均处理时长（小时），无数据时返回 null
     */
    @Select("SELECT AVG(process_time) FROM mv_feedback WHERE process_time IS NOT NULL AND process_time > 0")
    Double avgFeedbackProcessTime();

    // ==================== 企业入驻用户相关 ====================

    /**
     * 获取下一个企业用户ID。
     * @return 下一个可用的企业用户ID
     */
    default long nextEnterpriseUserId() {
        return nextSequence("enterprise_user");
    }

    /**
     * 统计指定账号的企业用户数量。
     * @param account 账号
     * @return 企业用户数量
     */
    @Select("SELECT COUNT(*) FROM mv_enterprise_user WHERE account = #{account}")
    int countEnterpriseUserByAccount(@Param("account") String account);

    /**
     * 根据账号锁定查询企业用户信息（FOR UPDATE）。
     * 登录与改密共用同一把行锁，串行化密码校验/会话签发与改密撤销。
     * @param account 企业用户账号
     * @return 企业用户信息
     */
    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          enterprise_name AS enterpriseName,
          enterprise_id AS enterpriseId,
          contact_name AS contactName,
          phone,
          status,
          apply_id AS applyId,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
          enterprise_verified AS enterpriseVerified
        FROM mv_enterprise_user
        WHERE account = #{account}
        LIMIT 1
        FOR UPDATE
        """)
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    EnterpriseUserItem lockEnterpriseUserByAccount(@Param("account") String account);

    /**
     * 根据ID查询企业用户信息。
     * @param id 企业用户ID
     * @return 企业用户信息
     */
    @Select("""
        SELECT
          id,
          account,
          login_password AS passwordHash,
          enterprise_name AS enterpriseName,
          enterprise_id AS enterpriseId,
          contact_name AS contactName,
          phone,
          status,
          apply_id AS applyId,
          DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
          enterprise_verified AS enterpriseVerified
        FROM mv_enterprise_user
        WHERE id = #{id}
        """)
    EnterpriseUserItem getEnterpriseUserById(@Param("id") long id);

    /**
     * 插入企业用户记录。
     * @return 插入行数
     */
    @Insert("""
        INSERT INTO mv_enterprise_user (
          id, account, login_password, enterprise_name, enterprise_id, contact_name, phone, status, apply_id
        ) VALUES (
          #{id}, #{account}, #{password}, #{enterpriseName}, #{enterpriseId}, #{contactName}, #{phone}, #{status}, #{applyId}
        )
        """)
    int insertEnterpriseUser(
        @Param("id") long id,
        @Param("account") String account,
        @Param("password") String password,
        @Param("enterpriseName") String enterpriseName,
        @Param("enterpriseId") Long enterpriseId,
        @Param("contactName") String contactName,
        @Param("phone") String phone,
        @Param("status") String status,
        @Param("applyId") Long applyId
    );

    /**
     * 更新企业用户最后登录时间。
     * @param id 企业用户ID
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET last_login = NOW() WHERE id = #{id}")
    int updateEnterpriseUserLastLogin(@Param("id") long id);

    /**
     * 更新企业用户的登录密码哈希。
     * @param id 企业用户ID
     * @param passwordHash 新的密码哈希
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET login_password = #{passwordHash} WHERE id = #{id}")
    int updateEnterpriseUserPassword(@Param("id") long id, @Param("passwordHash") String passwordHash);

    /**
     * 更新企业用户的联系资料。
     * @param id 企业用户ID
     * @param contactName 联系人姓名
     * @param phone 联系电话
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET contact_name = #{contactName}, phone = #{phone} WHERE id = #{id}")
    int updateEnterpriseUserProfile(@Param("id") long id, @Param("contactName") String contactName, @Param("phone") String phone);

    /**
     * 更新企业用户的申请状态和申请ID。
     * @param id 企业用户ID
     * @param status 状态
     * @param applyId 申请ID
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET status = #{status}, apply_id = #{applyId} WHERE id = #{id}")
    int updateEnterpriseUserApply(@Param("id") long id, @Param("status") String status, @Param("applyId") Long applyId);

    // ==================== 入驻平台申请相关 ====================

    /**
     * 分页查询指定企业的申请记录列表（企业入驻端）。
     * 仅按核验企业 ID 或记录提交账号匹配，禁止名称兜底。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 申请记录列表
     */
    @Select("""
        SELECT
          a.id,
          a.apply_no AS applyNo,
          a.enterprise_name AS enterpriseName,
          a.contact_name AS contactName,
          a.contact_phone AS contactPhone,
          a.industry,
          a.scale,
          a.address,
          a.description,
          a.status,
          a.reason,
          DATE_FORMAT(a.submit_time, '%Y-%m-%d %H:%i') AS submitTime
        FROM mv_apply_record a
        WHERE (#{enterpriseId} IS NOT NULL AND a.enterprise_id = #{enterpriseId})
           OR a.owner_user_id = #{ownerUserId}
        ORDER BY a.submit_time DESC, a.id DESC
        LIMIT #{offset}, #{pageSize}
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementApplyItem> listSettlementApplies(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 统计指定企业的申请记录数量（企业入驻端）。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @return 申请记录数量
     */
    @Select("""
        SELECT COUNT(*)
        FROM mv_apply_record a
        WHERE (#{enterpriseId} IS NOT NULL AND a.enterprise_id = #{enterpriseId})
           OR a.owner_user_id = #{ownerUserId}
        """)
    long countSettlementApplies(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId
    );

    // ==================== 字典查询相关 ====================

    /**
     * 查询所有字典项。
     * @return 字典项列表
     */
    @Select("SELECT type, code, label, sort_order FROM mv_dict ORDER BY type, sort_order")
    List<com.medicalvalley.server.modules.dict.DictItem> listAllDicts();

    /**
     * 根据类型查询字典项。
     * @param type 字典类型
     * @return 字典项列表
     */
    @Select("SELECT type, code, label, sort_order FROM mv_dict WHERE type = #{type} ORDER BY sort_order")
    List<com.medicalvalley.server.modules.dict.DictItem> listDictsByType(@Param("type") String type);

    // ==================== 企业入驻平台专用查询 ====================

    /**
     * 分页查询入驻企业的合同列表。
     * 仅按核验企业 ID 匹配，禁止名称兜底。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 合同列表
     */
    @Select("""
        SELECT
          id,
          contract_no AS contractNo,
          enterprise_name AS enterpriseName,
          contract_type AS contractType,
          DATE_FORMAT(signing_date, '%Y-%m-%d') AS signingDate,
          DATE_FORMAT(expire_date, '%Y-%m-%d') AS expireDate,
          status,
          amount
        FROM mv_contract
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
        ORDER BY expire_date ASC, id DESC
        LIMIT #{offset}, #{pageSize}
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementContractItem> listSettlementContracts(
        @Param("enterpriseId") Long enterpriseId,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 统计入驻企业的合同数量。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @return 合同数量
     */
    @Select("""
        SELECT COUNT(*)
        FROM mv_contract
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
        """)
    long countSettlementContracts(@Param("enterpriseId") Long enterpriseId);

    /**
     * 分页查询入驻企业的维修工单列表。
     * 仅按核验企业 ID 或记录提交账号匹配，禁止名称兜底。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 维修工单列表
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
          IFNULL(handler_name, '-') AS handler,
          progress
        FROM mv_repair_order
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
           OR (enterprise_id IS NULL AND owner_user_id = #{ownerUserId})
        ORDER BY submit_time DESC, id DESC
        LIMIT #{offset}, #{pageSize}
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementRepairItem> listSettlementRepairs(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 统计入驻企业的维修工单数量。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @return 维修工单数量
     */
    @Select("""
        SELECT COUNT(*)
        FROM mv_repair_order
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
           OR (enterprise_id IS NULL AND owner_user_id = #{ownerUserId})
        """)
    long countSettlementRepairs(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId
    );

    /**
     * 分页查询已发布的公告列表（入驻平台视图）。
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 公告列表
     */
    @Select("""
        SELECT
          id,
          title,
          notice_type AS type,
          content,
          status,
          DATE_FORMAT(publish_time, '%Y-%m-%d %H:%i') AS publishTime,
          DATE_FORMAT(publish_date, '%Y-%m-%d') AS publishDate,
          publisher,
          views
        FROM mv_notice
        WHERE status = 'published'
        ORDER BY publish_date DESC, id DESC
        LIMIT #{offset}, #{pageSize}
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementNoticeItem> listSettlementNotices(
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 统计已发布的公告数量（入驻平台视图）。
     * @return 公告数量
     */
    @Select("SELECT COUNT(*) FROM mv_notice WHERE status = 'published'")
    long countSettlementNotices();

    /**
     * 分页查询入驻企业的意见反馈列表。
     * 仅按核验企业 ID 或记录提交账号匹配，禁止名称兜底。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 意见反馈列表
     */
    @Select("""
        SELECT
          id,
          feedback_type AS type,
          content,
          DATE_FORMAT(submit_time, '%Y-%m-%d %H:%i') AS submitTime,
          status,
          process_time AS processTime
        FROM mv_feedback
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
           OR (enterprise_id IS NULL AND owner_user_id = #{ownerUserId})
        ORDER BY submit_time DESC, id DESC
        LIMIT #{offset}, #{pageSize}
        """)
    List<com.medicalvalley.server.modules.settlement.SettlementFeedbackItem> listSettlementFeedbacks(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId,
        @Param("offset") int offset,
        @Param("pageSize") int pageSize
    );

    /**
     * 统计入驻企业的意见反馈数量。
     * @param enterpriseId 企业ID（未关联时为 null）
     * @param ownerUserId 提交账号ID
     * @return 意见反馈数量
     */
    @Select("""
        SELECT COUNT(*)
        FROM mv_feedback
        WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId})
           OR (enterprise_id IS NULL AND owner_user_id = #{ownerUserId})
        """)
    long countSettlementFeedbacks(
        @Param("enterpriseId") Long enterpriseId,
        @Param("ownerUserId") long ownerUserId
    );

    // ==================== Dashboard 统计查询 ====================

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

    @Select("SELECT enterprise_id FROM mv_apply_record WHERE id = #{id}")
    Long getApplyEnterpriseId(long id);

    @Update("UPDATE mv_apply_record SET owner_user_id = #{ownerId}, enterprise_id = NULL WHERE id = #{id}")
    int setApplyOwner(@Param("id") long id, @Param("ownerId") long ownerId);

    @Update("UPDATE mv_repair_order SET owner_user_id = #{ownerId} WHERE id = #{id}")
    int setRepairOwner(@Param("id") long id, @Param("ownerId") long ownerId);

    @Update("UPDATE mv_feedback SET owner_user_id = #{ownerId} WHERE id = #{id}")
    int setFeedbackOwner(@Param("id") String id, @Param("ownerId") long ownerId);

    /** 锁定读取必须绕过缓存，直接返回数据库当前账号状态。 */
    @Select("""
        SELECT id, account, login_password AS passwordHash, enterprise_name AS enterpriseName,
            enterprise_id AS enterpriseId, contact_name AS contactName, phone, status,
            apply_id AS applyId, DATE_FORMAT(last_login, '%Y-%m-%d %H:%i') AS lastLogin,
            enterprise_verified AS enterpriseVerified
        FROM mv_enterprise_user WHERE id = #{id} FOR UPDATE
        """)
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    EnterpriseUserItem lockEnterpriseUser(long id);

    record LockedApply(String name, Long enterpriseId, String status) {}

    @Select("SELECT enterprise_name AS name, enterprise_id AS enterpriseId, status FROM mv_apply_record WHERE id = #{id} FOR UPDATE")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    LockedApply lockApply(long id);

    @Select("SELECT owner_user_id FROM mv_apply_record WHERE id = #{id}")
    Long getApplyOwner(long id);
    @org.apache.ibatis.annotations.SelectProvider(type = ListSummaryMapper.Sql.class, method = "settlementBuckets")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    List<ListSummaryMapper.Bucket> settlementStatusCounts(@Param("resource") String resource,
        @Param("enterpriseId") Long enterpriseId, @Param("userId") long userId);
    record RepairSubmission(String requestHash, String responseJson) {}
    // FOR UPDATE：提交路径先锁账号再查凭证，必须用锁定读绕开 REPEATABLE READ 快照，
    // 否则并发重试在对方提交后仍读到空快照，导致凭证 INSERT 撞主键。
    @Select("SELECT request_hash AS requestHash,response_json AS responseJson FROM mv_repair_submission WHERE user_type=#{scope} AND user_id=#{userId} AND request_id=#{requestId} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    RepairSubmission repairSubmission(@Param("scope") String scope,@Param("userId") long userId,@Param("requestId") String requestId);
    @Insert("INSERT INTO mv_repair_submission(user_type,user_id,request_id,request_hash,response_json) VALUES(#{scope},#{userId},#{requestId},#{hash},#{response})")
    int saveRepairSubmission(@Param("scope") String scope,@Param("userId") long userId,@Param("requestId") String requestId,
        @Param("hash") String hash,@Param("response") String response);
    @Select("SELECT name,role_code AS role,id AS userId FROM mv_admin_user WHERE id=#{id} AND status='enabled' FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    com.medicalvalley.server.modules.auth.AuthUser lockEnabledAdmin(long id);
}

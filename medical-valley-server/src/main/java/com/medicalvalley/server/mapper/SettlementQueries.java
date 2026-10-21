package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.settlement.EnterpriseUserItem;
import java.util.List;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 企业端与字典查询。
 */
public interface SettlementQueries {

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
          process_time AS processTime,
          reply_content AS replyContent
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

    @org.apache.ibatis.annotations.SelectProvider(type = ListSummaryMapper.Sql.class, method = "settlementBuckets")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    List<ListSummaryMapper.Bucket> settlementStatusCounts(@Param("resource") String resource,
        @Param("enterpriseId") Long enterpriseId, @Param("userId") long userId);
}

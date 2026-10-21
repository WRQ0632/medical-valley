package com.medicalvalley.server.mapper;

import java.util.List;
import org.apache.ibatis.annotations.*;

/**
 * 查询和维护企业账号的归属核验状态，并保存可追溯的操作审计。
 * 所有授权变化均由服务层在事务中先锁定账号和企业记录。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Mapper
public interface EnterpriseVerificationMapper {
    /** 管理端企业账号列表行。 */
    record Account(long id, String account, String enterpriseName, Long enterpriseId, String boundEnterpriseName,
        boolean enterpriseVerified, String status, Long applyId, String applyStatus, Long applyOwnerId, long revision) {}
    /** 变更归属前锁定的企业账号状态。 */
    record State(long id, String account, Long enterpriseId, boolean enterpriseVerified, String status, Long applyId, long revision) {}
    /** 可供管理员绑定的有效企业。 */
    record Target(long id, String name, String status) {}
    /** 企业账号归属变更的审计记录。 */
    record Audit(long id, long userId, String account, long actorId, String actorName, String source, Long applyId,
        String action, Long beforeEnterpriseId, Long afterEnterpriseId, boolean beforeVerified, boolean afterVerified,
        String evidence, String createdAt) {}
    String FILTER = "WHERE (#{keyword} = '' OR u.account LIKE CONCAT('%',#{keyword},'%') OR u.enterprise_name LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%')) AND (#{verified} IS NULL OR u.enterprise_verified = #{verified})";
    /**
     * 分页查询账号及其核验、绑定和申请状态。
     * @param keyword 账号或企业名称关键词
     * @param verified 核验状态筛选；{@code null} 表示不过滤
     * @param offset 分页偏移量
     * @param limit 返回条数
     * @return 匹配的账号列表
     */
    @Select("SELECT u.id,u.account,u.enterprise_name AS enterpriseName,u.enterprise_id AS enterpriseId,e.name AS boundEnterpriseName,u.enterprise_verified AS enterpriseVerified,u.status,u.apply_id AS applyId,a.status AS applyStatus,a.owner_user_id AS applyOwnerId,u.verification_revision AS revision FROM mv_enterprise_user u LEFT JOIN mv_enterprise e ON e.id=u.enterprise_id LEFT JOIN mv_apply_record a ON a.id=u.apply_id " + FILTER + " ORDER BY u.id DESC LIMIT #{offset},#{limit}")
    List<Account> list(@Param("keyword") String keyword, @Param("verified") Boolean verified, @Param("offset") int offset, @Param("limit") int limit);
    /**
     * 统计符合筛选条件的企业账号数。
     * @param keyword 账号或企业名称关键词
     * @param verified 核验状态筛选；{@code null} 表示不过滤
     * @return 匹配的账号数
     */
    @Select("SELECT COUNT(*) FROM mv_enterprise_user u LEFT JOIN mv_enterprise e ON e.id=u.enterprise_id " + FILTER)
    long count(@Param("keyword") String keyword, @Param("verified") Boolean verified);
    /**
     * 在当前事务中锁定指定账号的归属状态和版本号。
     * @param id 企业用户 ID
     * @return 当前状态；账号不存在时返回 {@code null}
     */
    @Select("SELECT id,account,enterprise_id AS enterpriseId,enterprise_verified AS enterpriseVerified,status,apply_id AS applyId,verification_revision AS revision FROM mv_enterprise_user WHERE id=#{id} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    State lock(long id);
    /**
     * 企业删除或停用前锁定其全部已核验账号，供批量撤销授权。
     * @param enterpriseId 企业 ID
     * @return 按账号 ID 排序并锁定的核验账号
     */
    @Select("SELECT id,account,enterprise_id AS enterpriseId,enterprise_verified AS enterpriseVerified,status,apply_id AS applyId,verification_revision AS revision FROM mv_enterprise_user WHERE enterprise_id=#{enterpriseId} AND enterprise_verified=TRUE ORDER BY id FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    List<State> lockVerifiedByEnterprise(long enterpriseId);
    /**
     * 锁定待绑定企业，避免与企业停用或删除并发。
     * @param id 企业 ID
     * @return 企业记录；不存在时返回 {@code null}
     */
    @Select("SELECT id,name,status FROM mv_enterprise WHERE id=#{id} FOR SHARE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    Target lockTarget(long id);
    /**
     * 搜索有效企业名称或 ID，最多返回 30 条。
     * @param keyword 企业名称关键词或企业 ID
     * @return 候选企业列表
     */
    @Select("SELECT id,name,status FROM mv_enterprise WHERE status='active' AND (name LIKE CONCAT('%',#{keyword},'%') OR CAST(id AS CHAR)=#{keyword}) ORDER BY id LIMIT 30")
    List<Target> targets(String keyword);
    /**
     * 将账号绑定到指定企业并标记为已核验。
     * @param id 企业用户 ID
     * @param enterpriseId 企业 ID
     * @param name 企业名称快照
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET enterprise_id=#{enterpriseId},enterprise_verified=TRUE,enterprise_name=#{name},status='active',verification_revision=verification_revision+1 WHERE id=#{id}")
    int grant(@Param("id") long id,@Param("enterpriseId") long enterpriseId,@Param("name") String name);
    /**
     * 撤销账号的企业核验状态并递增版本号。
     * @param id 企业用户 ID
     * @return 更新行数
     */
    @Update("UPDATE mv_enterprise_user SET enterprise_verified=FALSE,verification_revision=verification_revision+1 WHERE id=#{id}")
    int revoke(long id);
    /**
     * 写入企业归属核验变更的审计记录。
     * @param event 操作者、变更前后状态和操作依据
     * @return 插入行数
     */
    @Insert("INSERT INTO mv_enterprise_verification_audit(user_id,account,actor_id,actor_name,source,apply_id,action,before_enterprise_id,after_enterprise_id,before_verified,after_verified,evidence) VALUES(#{userId},#{account},#{actorId},#{actorName},#{source},#{applyId},#{action},#{beforeEnterpriseId},#{afterEnterpriseId},#{beforeVerified},#{afterVerified},#{evidence})")
    int audit(Audit event);
    /**
     * 分页查询指定账号的核验审计记录。
     * @param id 企业用户 ID
     * @param offset 分页偏移量
     * @param limit 返回条数
     * @return 按时间倒序排列的审计记录
     */
    @Select("SELECT id,user_id AS userId,account,actor_id AS actorId,actor_name AS actorName,source,apply_id AS applyId,action,before_enterprise_id AS beforeEnterpriseId,after_enterprise_id AS afterEnterpriseId,before_verified AS beforeVerified,after_verified AS afterVerified,evidence,DATE_FORMAT(created_at,'%Y-%m-%d %H:%i:%s') AS createdAt FROM mv_enterprise_verification_audit WHERE user_id=#{id} ORDER BY id DESC LIMIT #{offset},#{limit}")
    List<Audit> audits(@Param("id") long id,@Param("offset") int offset,@Param("limit") int limit);
    /**
     * 统计指定账号的核验审计记录数。
     * @param id 企业用户 ID
     * @return 审计记录数
     */
    @Select("SELECT COUNT(*) FROM mv_enterprise_verification_audit WHERE user_id=#{id}")
    long auditCount(long id);
}

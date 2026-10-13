package com.medicalvalley.server.mapper;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface EnterpriseVerificationMapper {
    record Account(long id, String account, String enterpriseName, Long enterpriseId, String boundEnterpriseName,
        boolean enterpriseVerified, String status, Long applyId, String applyStatus, Long applyOwnerId, long revision) {}
    record State(long id, String account, Long enterpriseId, boolean enterpriseVerified, String status, Long applyId, long revision) {}
    record Target(long id, String name, String status) {}
    record Audit(long id, long userId, String account, long actorId, String actorName, String source, Long applyId,
        String action, Long beforeEnterpriseId, Long afterEnterpriseId, boolean beforeVerified, boolean afterVerified,
        String evidence, String createdAt) {}
    String FILTER = "WHERE (#{keyword} = '' OR u.account LIKE CONCAT('%',#{keyword},'%') OR u.enterprise_name LIKE CONCAT('%',#{keyword},'%') OR e.name LIKE CONCAT('%',#{keyword},'%')) AND (#{verified} IS NULL OR u.enterprise_verified = #{verified})";
    @Select("SELECT u.id,u.account,u.enterprise_name AS enterpriseName,u.enterprise_id AS enterpriseId,e.name AS boundEnterpriseName,u.enterprise_verified AS enterpriseVerified,u.status,u.apply_id AS applyId,a.status AS applyStatus,a.owner_user_id AS applyOwnerId,u.verification_revision AS revision FROM mv_enterprise_user u LEFT JOIN mv_enterprise e ON e.id=u.enterprise_id LEFT JOIN mv_apply_record a ON a.id=u.apply_id " + FILTER + " ORDER BY u.id DESC LIMIT #{offset},#{limit}")
    List<Account> list(@Param("keyword") String keyword, @Param("verified") Boolean verified, @Param("offset") int offset, @Param("limit") int limit);
    @Select("SELECT COUNT(*) FROM mv_enterprise_user u LEFT JOIN mv_enterprise e ON e.id=u.enterprise_id " + FILTER)
    long count(@Param("keyword") String keyword, @Param("verified") Boolean verified);
    @Select("SELECT id,account,enterprise_id AS enterpriseId,enterprise_verified AS enterpriseVerified,status,apply_id AS applyId,verification_revision AS revision FROM mv_enterprise_user WHERE id=#{id} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    State lock(long id);
    /** 企业删除/停用前锁定其全部已核验账号，供批量撤销授权。 */
    @Select("SELECT id,account,enterprise_id AS enterpriseId,enterprise_verified AS enterpriseVerified,status,apply_id AS applyId,verification_revision AS revision FROM mv_enterprise_user WHERE enterprise_id=#{enterpriseId} AND enterprise_verified=TRUE ORDER BY id FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    List<State> lockVerifiedByEnterprise(long enterpriseId);
    @Select("SELECT id,name,status FROM mv_enterprise WHERE id=#{id} FOR SHARE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    Target lockTarget(long id);
    @Select("SELECT id,name,status FROM mv_enterprise WHERE status='active' AND (name LIKE CONCAT('%',#{keyword},'%') OR CAST(id AS CHAR)=#{keyword}) ORDER BY id LIMIT 30")
    List<Target> targets(String keyword);
    @Update("UPDATE mv_enterprise_user SET enterprise_id=#{enterpriseId},enterprise_verified=TRUE,enterprise_name=#{name},status='active',verification_revision=verification_revision+1 WHERE id=#{id}")
    int grant(@Param("id") long id,@Param("enterpriseId") long enterpriseId,@Param("name") String name);
    @Update("UPDATE mv_enterprise_user SET enterprise_verified=FALSE,verification_revision=verification_revision+1 WHERE id=#{id}")
    int revoke(long id);
    @Insert("INSERT INTO mv_enterprise_verification_audit(user_id,account,actor_id,actor_name,source,apply_id,action,before_enterprise_id,after_enterprise_id,before_verified,after_verified,evidence) VALUES(#{userId},#{account},#{actorId},#{actorName},#{source},#{applyId},#{action},#{beforeEnterpriseId},#{afterEnterpriseId},#{beforeVerified},#{afterVerified},#{evidence})")
    int audit(Audit event);
    @Select("SELECT id,user_id AS userId,account,actor_id AS actorId,actor_name AS actorName,source,apply_id AS applyId,action,before_enterprise_id AS beforeEnterpriseId,after_enterprise_id AS afterEnterpriseId,before_verified AS beforeVerified,after_verified AS afterVerified,evidence,DATE_FORMAT(created_at,'%Y-%m-%d %H:%i:%s') AS createdAt FROM mv_enterprise_verification_audit WHERE user_id=#{id} ORDER BY id DESC LIMIT #{offset},#{limit}")
    List<Audit> audits(@Param("id") long id,@Param("offset") int offset,@Param("limit") int limit);
    @Select("SELECT COUNT(*) FROM mv_enterprise_verification_audit WHERE user_id=#{id}")
    long auditCount(long id);
}

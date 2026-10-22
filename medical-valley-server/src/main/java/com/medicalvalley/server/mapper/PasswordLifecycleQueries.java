package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import org.apache.ibatis.annotations.*;

/** 账号持久状态是须改密事实来源；旧会话JSON不能覆盖它。 */
public interface PasswordLifecycleQueries {
    @Select("SELECT password_change_required FROM mv_admin_user WHERE id = #{id}")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    boolean isAdminPasswordChangeRequired(@Param("id") long id);

    @Select("SELECT password_change_required FROM mv_enterprise_user WHERE id = #{id}")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    boolean isEnterprisePasswordChangeRequired(@Param("id") long id);

    @Select("SELECT password_change_required FROM mv_enterprise_user WHERE id = #{id} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    boolean lockEnterprisePasswordChangeRequired(@Param("id") long id);

    @Update("UPDATE mv_admin_user SET password_change_required = #{required} WHERE id = #{id}")
    int setAdminPasswordChangeRequired(@Param("id") long id, @Param("required") boolean required);

    @Update("UPDATE mv_enterprise_user SET password_change_required = #{required} WHERE id = #{id}")
    int setEnterprisePasswordChangeRequired(@Param("id") long id, @Param("required") boolean required);

    @Select("SELECT id, account, login_password AS passwordHash, name, role_code AS role, department, status FROM mv_admin_user WHERE id = #{id} FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    AdminAuthRecord lockAdminAuthById(@Param("id") long id);
}

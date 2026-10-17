package com.medicalvalley.server.mapper;

import com.medicalvalley.server.modules.admin.AdminDepartmentCount;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminRoleCount;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import java.util.List;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 管理员认证与管理查询。
 */
public interface AdminQueries {

    /** 管理员写入的统一锁，复用已有发号器行，不改变序列值。必须在事务内先于账号行取得。 */
    @Select("SELECT value FROM mv_id_generator WHERE name = 'admin' FOR UPDATE")
    @Options(useCache = false, flushCache = Options.FlushCachePolicy.TRUE)
    long lockAdminMutations();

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

    @Select("SELECT name,role_code AS role,id AS userId FROM mv_admin_user WHERE id=#{id} AND status='enabled' FOR UPDATE")
    @Options(useCache=false, flushCache=Options.FlushCachePolicy.TRUE)
    com.medicalvalley.server.modules.auth.AuthUser lockEnabledAdmin(long id);
}

package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminDistributionResponse;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理员服务
 * 提供系统管理员的增删改查功能，包括账号管理和密码管理
 */
@Service
public class AdminService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final SessionService sessionService;

    public AdminService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher, SessionService sessionService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.sessionService = sessionService;
    }

    /**
     * 分页查询管理员列表
     *
     * @param keyword 搜索关键字（匹配账号、姓名）
     * @param role 角色筛选
     * @param department 部门筛选
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的管理员列表
     */
    public PageResponse<AdminItem> listAdmins(String keyword, String role, String department, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<AdminItem> records = parkQueryMapper.listAdmins(keyword, role, department, offset, pageSize);
        long total = parkQueryMapper.countAdminsByFilter(keyword, role, department);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 获取管理员分布统计（角色分布、部门人员分布）
     * 列表分页后，图表不再依赖当前页数据，由本方法全量聚合
     *
     * @return 管理员分布统计数据
     */
    public AdminDistributionResponse getDistribution() {
        return new AdminDistributionResponse(
            parkQueryMapper.countAdminsByRole(),
            parkQueryMapper.countAdminsByDepartment()
        );
    }

    /**
     * 根据ID获取管理员详情
     *
     * @param id 管理员ID
     * @return 管理员信息，不存在则返回null
     */
    public AdminItem getAdmin(long id) {
        return parkQueryMapper.getAdmin(id);
    }

    /**
     * 创建新管理员
     *
     * @param request 管理员信息请求
     * @return 创建后的管理员信息
     * @throws IllegalArgumentException 账号已存在或密码为空时抛出
     */
    @Transactional
    public AdminItem createAdmin(AdminUpsertRequest request) {
        validateAdminAccount(request.account(), null);
        String password = normalizePassword(request.password(), true);
        long id = parkQueryMapper.nextAdminId();
        parkQueryMapper.insertAdmin(
            id, request.account().trim(), passwordHasher.hash(password),
            request.name().trim(), request.role().trim(), request.department().trim(),
            request.phone().trim(), request.status().trim()
        );
        return parkQueryMapper.getAdmin(id);
    }

    /**
     * 更新管理员信息
     * 可选择性更新密码（仅当password字段不为空时）；
     * 改密成功后踢掉该管理员的全部会话（本接口拿不到被改者的 token，一律强制重新登录）。
     * 事务起始锁定该管理员行，与登录共用同一把行锁，避免改密撤销与登录签发并发交错。
     *
     * @param id 管理员ID
     * @param request 新的管理员信息
     * @return 更新后的管理员信息
     * @throws IllegalArgumentException 管理员不存在或账号已存在时抛出
     */
    @Transactional
    public AdminItem updateAdmin(long id, AdminUpsertRequest request) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        if (isEnabledSuper(current) && demotesOrDisablesSuper(request)) {
            // 锁序统一为「先锁全部可用超管行（计数），再锁目标行」，避免两个并发降级互持行锁死锁
            int enabledSupers = parkQueryMapper.countEnabledSuperAdmins();
            current = parkQueryMapper.lockAdminById(id);
            if (current == null) {
                throw new IllegalArgumentException("管理员不存在");
            }
            // 最后一个可用超级管理员不允许被降级或禁用，否则系统将无人可管理管理员
            if (isEnabledSuper(current) && demotesOrDisablesSuper(request) && enabledSupers <= 1) {
                throw new IllegalArgumentException("系统至少保留一个可用的超级管理员");
            }
        } else {
            current = parkQueryMapper.lockAdminById(id);
            if (current == null) {
                throw new IllegalArgumentException("管理员不存在");
            }
        }
        validateAdminAccount(request.account(), id);
        parkQueryMapper.updateAdmin(
            id, request.account().trim(), request.name().trim(),
            request.role().trim(), request.department().trim(), request.phone().trim(), request.status().trim()
        );
        if (request.password() != null && !request.password().isBlank()) {
            parkQueryMapper.updateAdminPassword(id, passwordHasher.hash(normalizePassword(request.password(), false)));
            sessionService.removeOtherAdminSessions(id, null);
        }
        return parkQueryMapper.getAdmin(id);
    }

    /**
     * 删除管理员
     * 最后一个可用超级管理员不允许删除，否则系统将无人可管理管理员
     *
     * @param id 管理员ID
     * @throws IllegalArgumentException 管理员不存在或为最后一个可用超级管理员时抛出
     */
    @Transactional
    public void deleteAdmin(long id) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        if ("super".equals(current.role()) && "enabled".equals(current.status())
                && parkQueryMapper.countEnabledSuperAdmins() <= 1) {
            throw new IllegalArgumentException("系统至少保留一个可用的超级管理员");
        }
        parkQueryMapper.deleteAdmin(id);
    }

    /**
     * 验证管理员账号唯一性
     */
    private void validateAdminAccount(String account, Long excludeId) {
        if (parkQueryMapper.countAdminByAccount(account.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("管理员账号已存在");
        }
    }

    private boolean isEnabledSuper(AdminItem admin) {
        return "super".equals(admin.role()) && "enabled".equals(admin.status());
    }

    private boolean demotesOrDisablesSuper(AdminUpsertRequest request) {
        return !"super".equals(request.role().trim()) || !"enabled".equals(request.status().trim());
    }

    /**
     * 规范化密码
     * 密码保留原文（不做 trim），但拒绝首尾含空白字符的密码，
     * 避免保存一个用户难以察觉差异的密码。
     * @param password 密码值
     * @param required 是否必填
     */
    private String normalizePassword(String password, boolean required) {
        if (password == null || password.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("密码不能为空");
            }
            return null;
        }
        if (!password.equals(password.trim())) {
            throw new IllegalArgumentException("密码首尾不能包含空白字符");
        }
        return password;
    }
}

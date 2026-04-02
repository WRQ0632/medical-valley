package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 入驻企业管理服务
 * 为入驻企业提供用户注册、登录、申请、合同、报修、公告查看等功能
 */
@Service
public class SettlementService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final ApplyService applyService;
    private final RepairService repairService;
    private final SessionService sessionService;

    public SettlementService(
            ParkQueryMapper parkQueryMapper,
            PasswordHasher passwordHasher,
            ApplyService applyService,
            RepairService repairService,
            SessionService sessionService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.applyService = applyService;
        this.repairService = repairService;
        this.sessionService = sessionService;
    }

    /**
     * 入驻企业用户注册
     * 创建新的企业用户账号并自动登录
     *
     * @param request 注册请求，包含账号、密码、企业名称、联系人等信息
     * @return 登录响应，包含token和用户信息
     * @throws IllegalArgumentException 账号已存在时抛出
     */
    @Transactional
    public SettlementLoginResponse register(SettlementRegisterRequest request) {
        String account = request.account().trim();
        String password = request.password().trim();
        String enterpriseName = request.enterpriseName().trim();
        String contactName = request.contactName().trim();
        String phone = request.phone().trim();

        if (parkQueryMapper.countEnterpriseUserByAccount(account) > 0) {
            throw new IllegalArgumentException("账号已存在");
        }

        long id = parkQueryMapper.nextEnterpriseUserId();
        parkQueryMapper.insertEnterpriseUser(
            id,
            account,
            passwordHasher.hash(password),
            enterpriseName,
            contactName,
            phone,
            "active",
            null
        );

        String token = "settlement-" + UUID.randomUUID();
        parkQueryMapper.updateEnterpriseUserLastLogin(id);
        SettlementAuthUser user = new SettlementAuthUser(account, enterpriseName, id);
        sessionService.saveSettlementSession(token, user);

        return new SettlementLoginResponse(token, user, null);
    }

    /**
     * 入驻企业用户登录
     * 验证账号密码，成功后创建会话并返回登录凭证
     *
     * @param request 登录请求，包含账号和密码
     * @return 登录响应，包含token、用户信息和企业申请ID
     * @throws IllegalArgumentException 账号不存在、密码错误或账号被禁用时抛出
     */
    @Transactional
    public SettlementLoginResponse login(SettlementLoginRequest request) {
        String account = request.account().trim();
        String password = request.password().trim();

        EnterpriseUserItem enterpriseUser = parkQueryMapper.findEnterpriseUserByAccount(account);
        if (enterpriseUser == null) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        if (!passwordHasher.matches(password, enterpriseUser.passwordHash())) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        if (!"active".equalsIgnoreCase(enterpriseUser.status())) {
            throw new IllegalArgumentException("账号已被禁用");
        }

        String token = "settlement-" + UUID.randomUUID();
        parkQueryMapper.updateEnterpriseUserLastLogin(enterpriseUser.id());
        SettlementAuthUser user = new SettlementAuthUser(account, enterpriseUser.enterpriseName(), enterpriseUser.id());
        sessionService.saveSettlementSession(token, user);

        return new SettlementLoginResponse(token, user, enterpriseUser.applyId());
    }

    /**
     * 获取当前登录的入驻企业用户
     *
     * @param token 登录凭证
     * @return 当前登录用户信息
     * @throws IllegalArgumentException 未登录或登录已过期时抛出
     */
    public SettlementAuthUser getCurrentUser(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        SettlementAuthUser user = sessionService.getSettlementUser(token);
        if (user == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        return user;
    }

    /**
     * 入驻企业用户登出
     *
     * @param token 登录凭证
     */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessionService.removeSettlementSession(token);
        }
    }

    /**
     * 提交入驻申请
     * 入驻企业通过此方法提交入驻申请
     *
     * @param token 登录凭证
     * @param request 申请请求，包含联系人姓名和电话
     * @return 登录响应，包含更新后的用户信息
     * @throws IllegalArgumentException 未登录时抛出
     */
    @Transactional
    public SettlementLoginResponse submitApply(String token, SettlementApplyRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }

        ApplyUpsertRequest applyRequest = new ApplyUpsertRequest(
            currentUser.enterpriseName(),
            request.contactName() != null ? request.contactName() : currentUser.enterpriseName(),
            request.phone() != null ? request.phone() : "",
            "",
            "pending",
            null
        );

        var applyItem = applyService.createApply(applyRequest);

        parkQueryMapper.updateEnterpriseUserApply(
            currentUser.enterpriseUserId(),
            "pending",
            applyItem.id()
        );

        return new SettlementLoginResponse(
            token,
            new SettlementAuthUser(currentUser.account(), currentUser.enterpriseName(), currentUser.enterpriseUserId()),
            applyItem.id()
        );
    }

    /**
     * 查看入驻企业的申请记录列表
     *
     * @param token 登录凭证
     * @return 当前企业的所有申请记录
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementApplyItem> listApplies(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }

        List<SettlementApplyItem> records = parkQueryMapper.listSettlementApplies(currentUser.enterpriseUserId());
        return PageResponse.of(records);
    }

    // ==================== 合同相关 ====================

    /**
     * 查看入驻企业的合同列表
     *
     * @param token 登录凭证
     * @return 当前企业的所有合同记录
     * @throws IllegalArgumentException 未登录时抛出
     */
    public List<SettlementContractItem> listContracts(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementContracts(currentUser.enterpriseName());
    }

    // ==================== 报修相关 ====================

    /**
     * 提交报修请求
     * 入驻企业通过此方法提交设施报修
     *
     * @param token 登录凭证
     * @param request 报修请求，包含报修类型、内容、报修人信息
     * @return 创建的报修记录
     * @throws IllegalArgumentException 未登录时抛出
     */
    @Transactional
    public SettlementRepairItem submitRepair(String token, SettlementRepairRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }

        RepairUpsertRequest repairRequest = new RepairUpsertRequest(
            currentUser.enterpriseName(),
            request.repairType(),
            request.content(),
            request.reporter(),
            request.phone(),
            "pending",
            null,
            0
        );

        RepairItem result = repairService.createRepair(repairRequest);
        return new SettlementRepairItem(
            result.id(),
            result.repairNo(),
            result.type(),
            result.content(),
            result.reporter(),
            result.phone(),
            result.submitTime(),
            result.status(),
            result.handler(),
            result.progress()
        );
    }

    /**
     * 查看入驻企业的报修记录列表
     *
     * @param token 登录凭证
     * @return 当前企业的所有报修记录
     * @throws IllegalArgumentException 未登录时抛出
     */
    public List<SettlementRepairItem> listRepairs(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementRepairs(currentUser.enterpriseName());
    }

    // ==================== 公告相关 ====================

    /**
     * 查看系统公告列表
     *
     * @param token 登录凭证
     * @return 所有已发布的公告列表
     * @throws IllegalArgumentException 未登录时抛出
     */
    public List<SettlementNoticeItem> listNotices(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementNotices();
    }
}

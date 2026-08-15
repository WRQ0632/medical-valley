package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackUpsertRequest;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
    private final FeedbackService feedbackService;
    private final SessionService sessionService;

    public SettlementService(
            ParkQueryMapper parkQueryMapper,
            PasswordHasher passwordHasher,
            ApplyService applyService,
            RepairService repairService,
            FeedbackService feedbackService,
            SessionService sessionService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.applyService = applyService;
        this.repairService = repairService;
        this.feedbackService = feedbackService;
        this.sessionService = sessionService;
    }

    /**
     * 入驻企业用户注册
     * 创建新的企业用户账号并自动登录；企业已建档时同步写入 enterprise_id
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
        Long enterpriseId = parkQueryMapper.findEnterpriseIdByName(enterpriseName);
        parkQueryMapper.insertEnterpriseUser(
            id,
            account,
            passwordHasher.hash(password),
            enterpriseName,
            enterpriseId,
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

        // 明文或旧格式密码在登录成功时自动升级为 PBKDF2 哈希
        if (passwordHasher.needsUpgrade(enterpriseUser.passwordHash())) {
            parkQueryMapper.updateEnterpriseUserPassword(enterpriseUser.id(), passwordHasher.hash(password));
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

        String enterpriseName = request.enterpriseName() != null && !request.enterpriseName().isBlank()
            ? request.enterpriseName()
            : currentUser.enterpriseName();
        String contactName = request.contactName() != null && !request.contactName().isBlank()
            ? request.contactName()
            : currentUser.enterpriseName();
        String contactPhone = request.contactPhone() != null ? request.contactPhone() : "";

        ApplyUpsertRequest applyRequest = new ApplyUpsertRequest(
            enterpriseName,
            contactName,
            contactPhone,
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
            "pending",
            null,
            request.industry(),
            request.scale(),
            request.address(),
            request.description()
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
     * 查看入驻企业的申请记录列表（分页）
     * 优先按 enterprise_id 过滤，未关联用户/老数据回退 enterprise_name 匹配
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的申请记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementApplyItem> listApplies(String token, int page, int pageSize) {
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementApplyItem> records = parkQueryMapper.listSettlementApplies(
            user.enterpriseId(), user.enterpriseName(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementApplies(user.enterpriseId(), user.enterpriseName());
        return PageResponse.of(records, total, page, pageSize);
    }

    // ==================== 合同相关 ====================

    /**
     * 查看入驻企业的合同列表（分页）
     * 优先按 enterprise_id 过滤，未关联用户/老数据回退 enterprise_name 匹配
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的合同记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementContractItem> listContracts(String token, int page, int pageSize) {
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementContractItem> records = parkQueryMapper.listSettlementContracts(
            user.enterpriseId(), user.enterpriseName(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementContracts(user.enterpriseId(), user.enterpriseName());
        return PageResponse.of(records, total, page, pageSize);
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
        EnterpriseUserItem user = requireEnterpriseUser(token);

        String submitTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        RepairUpsertRequest repairRequest = new RepairUpsertRequest(
            user.enterpriseName(),
            user.enterpriseId(),
            request.repairType(),
            request.content(),
            request.reporter(),
            request.phone(),
            submitTime,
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
     * 查看入驻企业的报修记录列表（分页）
     * 优先按 enterprise_id 过滤，未关联用户/老数据回退 enterprise_name 匹配
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的报修记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementRepairItem> listRepairs(String token, int page, int pageSize) {
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementRepairItem> records = parkQueryMapper.listSettlementRepairs(
            user.enterpriseId(), user.enterpriseName(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementRepairs(user.enterpriseId(), user.enterpriseName());
        return PageResponse.of(records, total, page, pageSize);
    }

    // ==================== 意见反馈相关 ====================

    /**
     * 提交意见反馈
     * 入驻企业通过此方法提交意见或建议，以企业名称作为反馈人
     *
     * @param token 登录凭证
     * @param request 反馈请求，包含反馈类型、内容
     * @return 创建的反馈记录
     * @throws IllegalArgumentException 未登录时抛出
     */
    @Transactional
    public SettlementFeedbackItem submitFeedback(String token, SettlementFeedbackRequest request) {
        EnterpriseUserItem user = requireEnterpriseUser(token);

        String submitTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        FeedbackUpsertRequest feedbackRequest = new FeedbackUpsertRequest(
            user.enterpriseName(),
            user.enterpriseId(),
            request.feedbackType(),
            request.content(),
            submitTime,
            "pending",
            0
        );

        FeedbackItem result = feedbackService.createFeedback(feedbackRequest);
        return new SettlementFeedbackItem(
            result.id(),
            result.type(),
            result.content(),
            result.submitTime(),
            result.status(),
            result.processTime()
        );
    }

    /**
     * 查看入驻企业的意见反馈列表（分页）
     * 优先按 enterprise_id 过滤，未关联用户/老数据回退 user_name（企业名称）匹配
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的反馈记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementFeedbackItem> listFeedbacks(String token, int page, int pageSize) {
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementFeedbackItem> records = parkQueryMapper.listSettlementFeedbacks(
            user.enterpriseId(), user.enterpriseName(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementFeedbacks(user.enterpriseId(), user.enterpriseName());
        return PageResponse.of(records, total, page, pageSize);
    }

    // ==================== 企业资料相关 ====================

    /**
     * 查看当前企业的资料信息
     *
     * @param token 登录凭证
     * @return 企业资料
     * @throws IllegalArgumentException 未登录时抛出
     */
    public SettlementProfileItem getProfile(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        return toProfileItem(parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId()));
    }

    /**
     * 更新当前企业的联系资料（联系人、电话）
     *
     * @param token 登录凭证
     * @param request 资料更新请求
     * @return 更新后的企业资料
     * @throws IllegalArgumentException 未登录时抛出
     */
    @Transactional
    public SettlementProfileItem updateProfile(String token, SettlementProfileUpdateRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        parkQueryMapper.updateEnterpriseUserProfile(
            currentUser.enterpriseUserId(), request.contactName().trim(), request.phone().trim()
        );
        return toProfileItem(parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId()));
    }

    /**
     * 修改当前企业用户的登录密码
     *
     * @param token 登录凭证
     * @param request 修改密码请求，包含原密码和新密码
     * @throws IllegalArgumentException 未登录或原密码错误时抛出
     */
    @Transactional
    public void changePassword(String token, SettlementPasswordUpdateRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        EnterpriseUserItem enterpriseUser = parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId());
        if (enterpriseUser == null || !passwordHasher.matches(request.oldPassword(), enterpriseUser.passwordHash())) {
            throw new IllegalArgumentException("原密码错误");
        }
        parkQueryMapper.updateEnterpriseUserPassword(enterpriseUser.id(), passwordHasher.hash(request.newPassword()));
    }

    /**
     * 将企业用户实体转换为资料视图。
     */
    private SettlementProfileItem toProfileItem(EnterpriseUserItem user) {
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return new SettlementProfileItem(
            user.account(), user.enterpriseName(), user.contactName(), user.phone(), user.status(), user.lastLogin()
        );
    }

    // ==================== 公告相关 ====================

    /**
     * 查看系统公告列表（分页）
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 已发布的公告分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementNoticeItem> listNotices(String token, int page, int pageSize) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        int offset = (page - 1) * pageSize;
        List<SettlementNoticeItem> records = parkQueryMapper.listSettlementNotices(offset, pageSize);
        long total = parkQueryMapper.countSettlementNotices();
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 解析当前登录企业用户的完整信息（含 enterprise_id）。
     * 每次请求实时查询数据库，企业建档/改名后无需重新登录即可生效。
     */
    private EnterpriseUserItem requireEnterpriseUser(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        EnterpriseUserItem user = parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }
}

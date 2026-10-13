package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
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
import org.springframework.dao.DuplicateKeyException;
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
     * 创建新的企业用户账号并自动登录；企业归属须由管理员核验
     *
     * @param request 注册请求，包含账号、密码、企业名称、联系人等信息
     * @return 登录响应，包含token和用户信息
     * @throws IllegalArgumentException 账号已存在时抛出
     */
    @Transactional
    public SettlementLoginResponse register(SettlementRegisterRequest request) {
        String account = request.account().trim();
        String password = requireVerbatimPassword(request.password());
        String enterpriseName = request.enterpriseName().trim();
        String contactName = request.contactName().trim();
        String phone = request.phone().trim();

        if (parkQueryMapper.countEnterpriseUserByAccount(account) > 0) {
            throw new IllegalArgumentException("账号已存在");
        }

        long id = parkQueryMapper.nextEnterpriseUserId();
        Long enterpriseId = null;
        try {
            parkQueryMapper.insertEnterpriseUser(
                id,
                account,
                passwordHasher.hash(password),
                enterpriseName,
                enterpriseId,
                contactName,
                phone,
                "pending",
                null
            );
        } catch (DuplicateKeyException e) {
            // 并发注册同一账号时唯一键兜底，转为可读的 400 而非 500
            throw new IllegalArgumentException("账号已存在");
        }

        String token = "settlement-" + UUID.randomUUID();
        parkQueryMapper.updateEnterpriseUserLastLogin(id);
        SettlementAuthUser user = new SettlementAuthUser(account, enterpriseName, id);
        sessionService.saveSettlementSession(token, user);

        return new SettlementLoginResponse(token, user, null);
    }

    /**
     * 入驻企业用户登录
     * 验证账号密码，成功后创建会话并返回登录凭证。
     * 全程持有账号行锁并与改密共用，保证密码校验、会话签发与改密撤销串行；
     * 密码保留原文比对（不做 trim），与注册/改密的存储口径一致。
     *
     * @param request 登录请求，包含账号和密码
     * @return 登录响应，包含token、用户信息和企业申请ID
     * @throws IllegalArgumentException 账号不存在、密码错误或账号被禁用时抛出
     */
    @Transactional
    public SettlementLoginResponse login(SettlementLoginRequest request) {
        String account = request.account().trim();
        String password = request.password();

        EnterpriseUserItem enterpriseUser = parkQueryMapper.lockEnterpriseUserByAccount(account);
        if (enterpriseUser == null) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        if (!passwordHasher.matches(password, enterpriseUser.passwordHash())) {
            throw new IllegalArgumentException("账号或密码错误");
        }
        if (!("active".equalsIgnoreCase(enterpriseUser.status()) || "pending".equalsIgnoreCase(enterpriseUser.status()))) {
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
        EnterpriseUserItem current = parkQueryMapper.getEnterpriseUserById(user.enterpriseUserId());
        if (current == null) {
            sessionService.removeSettlementSession(token);
            throw new IllegalArgumentException("账号不存在，请重新登录");
        }
        if (!("active".equals(current.status()) || "pending".equals(current.status()))) {
            sessionService.removeSettlementSession(token);
            throw new SecurityException("账号已被禁用，请重新登录");
        }
        return new SettlementAuthUser(current.account(), current.enterpriseName(), current.id());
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

        // 使用锁定读取返回的当前行，不能再通过普通查询读取旧缓存或事务快照。
        EnterpriseUserItem applicant = parkQueryMapper.lockEnterpriseUser(currentUser.enterpriseUserId());
        if (applicant == null || !("active".equals(applicant.status()) || "pending".equals(applicant.status()))) {
            throw new IllegalArgumentException("账号不存在或已被禁用，请重新登录");
        }
        var previousApply = applicant.applyId() == null ? null : parkQueryMapper.lockApply(applicant.applyId());
        if (applicant.enterpriseVerified() || (previousApply != null
                && List.of("pending", "processing").contains(previousApply.status()))) {
            throw new IllegalArgumentException("已有待审核申请或已核验企业，请联系园区管理员");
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

        var applyItem = applyService.createApplyForUser(applyRequest, currentUser.enterpriseUserId());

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
     * 仅核验后的企业 ID 与本人提交记录可见，禁止按名称兜底
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的申请记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementApplyItem> listApplies(String token, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementApplyItem> records = parkQueryMapper.listSettlementApplies(
            verifiedEnterpriseId(user), user.id(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementApplies(verifiedEnterpriseId(user), user.id());
        return PageResponse.of(records, total, page, pageSize);
    }

    // ==================== 合同相关 ====================

    /**
     * 查看入驻企业的合同列表（分页）
     * 仅核验后的企业 ID 与本人提交记录可见，禁止按名称兜底
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的合同记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementContractItem> listContracts(String token, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementContractItem> records = parkQueryMapper.listSettlementContracts(
            verifiedEnterpriseId(user), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementContracts(verifiedEnterpriseId(user));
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
        if (token == null || token.isBlank()) throw new IllegalArgumentException("未登录或登录已过期");
        var sessionUser = sessionService.getSettlementUser(token);
        if (sessionUser == null) throw new IllegalArgumentException("未登录或登录已过期");
        // 锁账号以串行化同账号的首次提交/重试，同时使用最新核验与禁用状态。
        // 禁用/已删除账号必须抛 SecurityException（403），不能使用 getCurrentUser——它会先一步抛参数错误（400）。
        EnterpriseUserItem user = parkQueryMapper.lockEnterpriseUser(sessionUser.enterpriseUserId());
        if (user == null || !java.util.Set.of("active","pending").contains(user.status())) throw new SecurityException("账号已被禁用，请重新登录");
        String requestId;
        try {
            if (request.requestId() == null || request.requestId().length() != 36) throw new IllegalArgumentException();
            requestId = UUID.fromString(request.requestId()).toString();
        } catch (IllegalArgumentException invalid) { throw new IllegalArgumentException("报修请求 ID 必须为 UUID"); }
        if (request.repairType() == null || request.content() == null || request.reporter() == null || request.phone() == null) throw new IllegalArgumentException("报修信息不完整");
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        try {
            byte[] normalized = json.writeValueAsBytes(List.of(request.repairType().trim(),request.content().trim(),request.reporter().trim(),request.phone().trim()));
            String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(normalized));
            var previous = parkQueryMapper.repairSubmission("settlement",user.id(), requestId);
            if (previous != null) {
                if (!hash.equals(previous.requestHash())) throw new com.medicalvalley.server.common.ResourceConflictException("同一报修请求 ID 不能用于不同内容，请确认后创建新请求");
                // 返回首次响应快照，不查询当前工单，不扩大撤权后的业务数据可见范围。
                return json.readValue(previous.responseJson(), SettlementRepairItem.class);
            }
            String submitTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            RepairItem result = repairService.createRepair(new RepairUpsertRequest(user.enterpriseName(),verifiedEnterpriseId(user),
                request.repairType(),request.content(),request.reporter(),request.phone(),submitTime,"pending",null,0));
            parkQueryMapper.setRepairOwner(result.id(), user.id());
            var response = new SettlementRepairItem(result.id(),result.repairNo(),result.type(),result.content(),result.reporter(),
                result.phone(),result.submitTime(),result.status(),result.handler(),result.progress());
            parkQueryMapper.saveRepairSubmission("settlement",user.id(),requestId,hash,json.writeValueAsString(response));
            return response;
        } catch (com.fasterxml.jackson.core.JsonProcessingException | java.security.NoSuchAlgorithmException error) {
            throw new IllegalStateException("报修提交凭证处理失败", error);
        }
    }

    /**
     * 查看入驻企业的报修记录列表（分页）
     * 仅核验后的企业 ID 与本人提交记录可见，禁止按名称兜底
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的报修记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementRepairItem> listRepairs(String token, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementRepairItem> records = parkQueryMapper.listSettlementRepairs(
            verifiedEnterpriseId(user), user.id(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementRepairs(verifiedEnterpriseId(user), user.id());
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
            verifiedEnterpriseId(user),
            request.feedbackType(),
            request.content(),
            submitTime,
            "pending",
            0
        );

        FeedbackItem result = feedbackService.createFeedback(feedbackRequest);
        parkQueryMapper.setFeedbackOwner(result.id(), user.id());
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
     * 仅核验后的企业 ID 与本人提交记录可见，禁止按名称兜底
     *
     * @param token 登录凭证
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 当前企业的反馈记录分页数据
     * @throws IllegalArgumentException 未登录时抛出
     */
    public PageResponse<SettlementFeedbackItem> listFeedbacks(String token, int page, int pageSize) {
        PageBounds.check(page, pageSize);
        EnterpriseUserItem user = requireEnterpriseUser(token);
        int offset = (page - 1) * pageSize;
        List<SettlementFeedbackItem> records = parkQueryMapper.listSettlementFeedbacks(
            verifiedEnterpriseId(user), user.id(), offset, pageSize
        );
        long total = parkQueryMapper.countSettlementFeedbacks(verifiedEnterpriseId(user), user.id());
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
     * 改密成功后踢掉该账号的其他会话，仅保留当前 token。
     * 锁定账号行，与登录共用同一把行锁，避免改密撤销与登录签发并发交错；
     * 新旧密码均保留原文（不做 trim），与注册/登录口径一致。
     *
     * @param token 登录凭证
     * @param request 修改密码请求，包含原密码和新密码
     * @throws IllegalArgumentException 未登录或原密码错误时抛出
     */
    @Transactional
    public void changePassword(String token, SettlementPasswordUpdateRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        EnterpriseUserItem enterpriseUser = parkQueryMapper.lockEnterpriseUser(currentUser.enterpriseUserId());
        if (enterpriseUser == null || !passwordHasher.matches(request.oldPassword(), enterpriseUser.passwordHash())) {
            throw new IllegalArgumentException("原密码错误");
        }
        parkQueryMapper.updateEnterpriseUserPassword(enterpriseUser.id(), passwordHasher.hash(requireVerbatimPassword(request.newPassword())));
        sessionService.removeOtherSettlementSessions(enterpriseUser.id(), token);
    }

    /**
     * 密码保留原文返回，拒绝首尾含空白字符的密码。
     */
    private String requireVerbatimPassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("密码不能为空");
        }
        if (!password.equals(password.trim())) {
            throw new IllegalArgumentException("密码首尾不能包含空白字符");
        }
        return password;
    }

    /**
     * 将企业用户实体转换为资料视图。
     */
    private SettlementProfileItem toProfileItem(EnterpriseUserItem user) {
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return new SettlementProfileItem(
            user.account(), user.enterpriseName(), user.contactName(), user.phone(), user.status(), user.lastLogin(), user.enterpriseVerified()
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
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<SettlementNoticeItem> records = parkQueryMapper.listSettlementNotices(offset, pageSize);
        long total = parkQueryMapper.countSettlementNotices();
        return PageResponse.of(records, total, page, pageSize);
    }

    @Transactional
    public java.util.Map<String, Long> statusCounts(String token, String resource) {
        if (!java.util.Set.of("apply", "contract", "repair", "feedback").contains(resource)) throw new IllegalArgumentException("不支持的企业统计资源");
        EnterpriseUserItem user = requireEnterpriseUser(token);
        return parkQueryMapper.settlementStatusCounts(resource, verifiedEnterpriseId(user), user.id()).stream()
            .collect(java.util.stream.Collectors.toMap(com.medicalvalley.server.mapper.ListSummaryMapper.Bucket::name,
                com.medicalvalley.server.mapper.ListSummaryMapper.Bucket::count));
    }

    /** 只有经过管理员核验的关联可用于业务数据访问。 */
    private Long verifiedEnterpriseId(EnterpriseUserItem user) {
        return user.enterpriseVerified() ? user.enterpriseId() : null;
    }

    private EnterpriseUserItem requireEnterpriseUser(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        EnterpriseUserItem user = parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }
}

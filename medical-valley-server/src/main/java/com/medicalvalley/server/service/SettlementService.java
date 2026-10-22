package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageBounds;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyItem;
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
    private final SettlementAuthService authService;
    private final ApplyService applyService;
    private final RepairService repairService;
    private final FeedbackService feedbackService;

    @org.springframework.beans.factory.annotation.Autowired
    public SettlementService(
            ParkQueryMapper parkQueryMapper,
            SettlementAuthService authService,
            ApplyService applyService,
            RepairService repairService,
            FeedbackService feedbackService) {
        this.parkQueryMapper = parkQueryMapper;
        this.authService = authService;
        this.applyService = applyService;
        this.repairService = repairService;
        this.feedbackService = feedbackService;
    }

    /** 保留直接构造入口，兼容现有服务单元测试。 */
    public SettlementService(
            ParkQueryMapper parkQueryMapper,
            PasswordHasher passwordHasher,
            ApplyService applyService,
            RepairService repairService,
            FeedbackService feedbackService,
            SessionService sessionService) {
        this(parkQueryMapper, new SettlementAuthService(parkQueryMapper, passwordHasher, sessionService),
            applyService, repairService, feedbackService);
    }

    /** 入驻企业用户注册。 */
    public SettlementLoginResponse register(SettlementRegisterRequest request) {
        return authService.register(request);
    }

    /** 入驻企业用户登录。 */
    public SettlementLoginResponse login(SettlementLoginRequest request) {
        return authService.login(request);
    }

    /** 业务身份不可使用须改密会话；me/改密另走身份解析。 */
    private SettlementAuthUser requireBusinessUser(String token) {
        var user = getCurrentUser(token);
        if (user.passwordChangeRequired()) throw new com.medicalvalley.server.security.PasswordChangeRequiredException();
        return user;
    }

    /** 身份查询允许返回受限账号，具体业务仍需门禁。 */
    public SettlementAuthUser getCurrentUser(String token) {
        return authService.getCurrentUser(token);
    }

    /** 入驻企业用户登出。 */
    public void logout(String token) {
        authService.logout(token);
    }

    /**
     * 提交入驻申请
     * 入驻企业通过此方法提交入驻申请
     *
     * @param token 登录凭证
     * @param request 申请请求，包含联系人姓名和电话
     * @return 提交结果，包含申请ID与申请编号
     * @throws IllegalArgumentException 未登录时抛出
     */
    @Transactional
    public SettlementApplySubmitResponse submitApply(String token, SettlementApplyRequest request) {
        SettlementAuthUser currentUser = requireBusinessUser(token);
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
        // 普通表单与办理任务（含 AI 草稿）都经过此入口，不能只依赖 Controller 的 @Valid。
        var submission = SettlementApplyValidation.forSubmission(request);

        ApplyUpsertRequest applyRequest = new ApplyUpsertRequest(
            submission.enterpriseName(),
            submission.contactName(),
            submission.contactPhone(),
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")),
            "pending",
            null,
            submission.industry(),
            submission.scale(),
            submission.address(),
            submission.description()
        );

        var applyItem = applyService.createApplyForUser(applyRequest, currentUser.enterpriseUserId());

        parkQueryMapper.updateEnterpriseUserApply(
            currentUser.enterpriseUserId(),
            "pending",
            applyItem.id()
        );

        return new SettlementApplySubmitResponse(
            applyItem.id(),
            applyItem.applyNo()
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

    /**
     * 校验指定申请对当前用户可见（材料上传等场景的归属校验）。
     * 与 listApplies 同规则：仅核验后的企业 ID 与本人提交记录可见，禁止按名称兜底。
     *
     * @param token 登录凭证
     * @param applyId 申请ID
     * @return 申请记录
     * @throws IllegalArgumentException 未登录、申请不存在或无权查看时抛出
     */
    public ApplyItem requireApplyVisible(String token, long applyId) {
        EnterpriseUserItem user = requireEnterpriseUser(token);
        ApplyItem apply = parkQueryMapper.getApply(applyId);
        if (apply == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        Long ownerUserId = parkQueryMapper.getApplyOwner(applyId);
        Long verifiedEnterpriseId = verifiedEnterpriseId(user);
        Long applyEnterpriseId = parkQueryMapper.getApplyEnterpriseId(applyId);
        boolean ownerMatches = ownerUserId != null && ownerUserId.equals(user.id());
        boolean enterpriseMatches = verifiedEnterpriseId != null && verifiedEnterpriseId.equals(applyEnterpriseId);
        if (!ownerMatches && !enterpriseMatches) {
            throw new IllegalArgumentException("无权访问该申请");
        }
        return apply;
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
        var sessionUser = authService.getSessionUser(token);
        if (sessionUser == null) throw new IllegalArgumentException("未登录或登录已过期");
        // 锁账号以串行化同账号的首次提交/重试，同时使用最新核验与禁用状态。
        // 禁用/已删除账号必须抛 SecurityException（403），不能使用 getCurrentUser——它会先一步抛参数错误（400）。
        EnterpriseUserItem user = parkQueryMapper.lockEnterpriseUser(sessionUser.enterpriseUserId());
        if (user == null || !java.util.Set.of("active","pending").contains(user.status())) throw new SecurityException("账号已被禁用，请重新登录");
        if (parkQueryMapper.lockEnterprisePasswordChangeRequired(user.id())) throw new com.medicalvalley.server.security.PasswordChangeRequiredException();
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

    /** 历史查询同样使用核验enterprise_id或未绑定记录的owner分支，禁止按名称兜底。 */
    @Transactional
    public com.medicalvalley.server.modules.repair.RepairHistory getRepairHistory(String token, long id) {
        var user = requireEnterpriseUser(token);
        if (parkQueryMapper.countVisibleRepair(id,verifiedEnterpriseId(user),user.id()) != 1) {
            throw new IllegalArgumentException("报修记录不存在或无权访问");
        }
        return repairService.getRepairHistory(id);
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
            0,
            null
        );

        FeedbackItem result = feedbackService.createFeedback(feedbackRequest);
        parkQueryMapper.setFeedbackOwner(result.id(), user.id());
        return new SettlementFeedbackItem(
            result.id(),
            result.type(),
            result.content(),
            result.submitTime(),
            result.status(),
            result.processTime(),
            result.replyContent()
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

    /** 修改当前企业用户的登录密码，并撤销该账号的其他会话。 */
    public void changePassword(String token, SettlementPasswordUpdateRequest request) {
        authService.changePassword(token, request);
    }

    /**
     * 查看当前企业的资料信息
     *
     * @param token 登录凭证
     * @return 企业资料
     * @throws IllegalArgumentException 未登录时抛出
     */
    public SettlementProfileItem getProfile(String token) {
        SettlementAuthUser currentUser = requireBusinessUser(token);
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
        SettlementAuthUser currentUser = requireBusinessUser(token);
        parkQueryMapper.updateEnterpriseUserProfile(
            currentUser.enterpriseUserId(), request.contactName().trim(), request.phone().trim()
        );
        return toProfileItem(parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId()));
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
        SettlementAuthUser currentUser = requireBusinessUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        PageBounds.check(page, pageSize);
        int offset = (page - 1) * pageSize;
        List<SettlementNoticeItem> records = parkQueryMapper.listSettlementNotices(offset, pageSize);
        long total = parkQueryMapper.countSettlementNotices();
        return PageResponse.of(records, total, page, pageSize);
    }

    /** 汇总当前企业用户可见资源的全量状态数量，不受列表分页影响。
     * @param token 企业用户会话令牌
     * @param resource 企业端支持的资源代码
     * @return 状态代码到记录数的映射
     */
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
        SettlementAuthUser currentUser = requireBusinessUser(token);
        EnterpriseUserItem user = parkQueryMapper.getEnterpriseUserById(currentUser.enterpriseUserId());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }
}

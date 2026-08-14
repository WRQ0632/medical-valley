package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.auth.AuthSession;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.auth.LoginResponse;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractUpsertRequest;
import com.medicalvalley.server.modules.dashboard.DashboardOverviewResponse;
import com.medicalvalley.server.modules.dashboard.DashboardChartDataResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseUpsertRequest;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackUpsertRequest;
import com.medicalvalley.server.modules.notice.NoticeItem;
import com.medicalvalley.server.modules.notice.NoticeUpsertRequest;
import com.medicalvalley.server.modules.parking.ParkingSpaceItem;
import com.medicalvalley.server.modules.parking.ParkingUpsertRequest;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.modules.space.SpaceItem;
import com.medicalvalley.server.modules.space.SpaceUpsertRequest;
import com.medicalvalley.server.security.PasswordHasher;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 园区综合查询服务
 * 提供园区管理系统的综合业务功能，包括用户认证、仪表盘统计、
 * 以及对企业、场地、申请、合同、车位、报修、公告、管理员、反馈等模块的CRUD操作
 */
@Service
public class ParkQueryService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final Map<String, AuthSession> sessions = new ConcurrentHashMap<>();

    public ParkQueryService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
    }

    // ==================== 认证相关 ====================

    /**
     * 管理员用户登录
     * @param request 登录请求，包含用户名和密码
     * @return 登录响应，包含token和用户信息
     */
    public LoginResponse login(LoginRequest request) {
        String username = request.username().trim();
        String rawPassword = request.password().trim();
        AdminAuthRecord admin = parkQueryMapper.findAdminAuthByAccount(username);
        if (admin == null || !"enabled".equalsIgnoreCase(admin.status())) {
            throw new IllegalArgumentException("账号或密码错误，或当前账号已被禁用");
        }
        if (!passwordHasher.matches(rawPassword, admin.passwordHash())) {
            throw new IllegalArgumentException("账号或密码错误，或当前账号已被禁用");
        }
        if (passwordHasher.needsUpgrade(admin.passwordHash())) {
            parkQueryMapper.updateAdminPassword(admin.id(), passwordHasher.hash(rawPassword));
        }

        String token = "park-" + UUID.randomUUID();
        parkQueryMapper.updateAdminLastLogin(admin.id());
        AuthUser user = new AuthUser(admin.name(), admin.role());
        sessions.put(token, new AuthSession(user, System.currentTimeMillis() + 8L * 60 * 60 * 1000));
        return new LoginResponse(token, user);
    }

    /**
     * 获取当前登录用户信息
     * @param token 用户token
     * @return 当前用户信息
     */
    public AuthUser getCurrentUser(String token) {
        return requireCurrentUser(token);
    }

    /**
     * 获取当前登录用户信息，如果未登录则抛出异常
     * @param token 用户token
     * @return 当前用户信息
     * @throws IllegalArgumentException 如果未登录或登录已过期
     */
    public AuthUser requireCurrentUser(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        AuthSession session = sessions.get(token);
        if (session == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        if (session.isExpired()) {
            sessions.remove(token);
            throw new IllegalArgumentException("登录已过期，请重新登录");
        }
        return session.user();
    }

    /**
     * 用户登出
     * @param token 用户token
     */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }

    // ==================== 仪表盘相关 ====================

    /**
     * 获取仪表盘概览数据
     * @return 仪表盘概览数据
     */
    public DashboardOverviewResponse getDashboardOverview() {
        int enterpriseCount = parkQueryMapper.countEnterprises();
        int totalSpaces = parkQueryMapper.countSpaces();
        int usedSpaces = parkQueryMapper.countUsedSpaces();
        int totalParkingSpaces = parkQueryMapper.countParkingSpaces();
        int occupiedParking = parkQueryMapper.countOccupiedParking();
        int spaceUsageRate = totalSpaces == 0 ? 0 : Math.round(usedSpaces * 100.0f / totalSpaces);
        int parkingUsageRate = totalParkingSpaces == 0 ? 0 : Math.round(occupiedParking * 100.0f / totalParkingSpaces);
        int pendingRepairCount = parkQueryMapper.countPendingRepairs();
        long pendingApplyCount = parkQueryMapper.countPendingApplies();
        long expiringContractCount = parkQueryMapper.countExpiringContracts();
        long unreadFeedbackCount = parkQueryMapper.countUnreadFeedback();
        return new DashboardOverviewResponse(
            enterpriseCount,
            spaceUsageRate,
            parkingUsageRate,
            pendingRepairCount,
            pendingApplyCount,
            expiringContractCount,
            unreadFeedbackCount
        );
    }

    /**
     * 获取仪表盘图表数据
     * @return 图表数据
     */
    public DashboardChartDataResponse getChartData() {
        int[] spaceTrendData = new int[6];
        int[] enterpriseGrowthData = new int[6];
        int[] repairTypeDistribution = new int[] {
            parkQueryMapper.countRepairsByTypeWater(),
            parkQueryMapper.countRepairsByTypeAc(),
            parkQueryMapper.countRepairsByTypeFire(),
            parkQueryMapper.countRepairsByTypeAccess(),
            parkQueryMapper.countRepairsByTypeOther()
        };
        int totalParking = parkQueryMapper.countParkingSpaces();
        int occupiedParking = parkQueryMapper.countOccupiedParking();
        int parkingUsageRate = totalParking == 0 ? 0 : Math.round(occupiedParking * 100.0f / totalParking);

        // Space trend data - calculate based on current month and simulate 6 months trend
        int totalSpaces = parkQueryMapper.countSpaces();
        int usedSpaces = parkQueryMapper.countUsedSpaces();
        int currentUsageRate = totalSpaces == 0 ? 0 : Math.round(usedSpaces * 100.0f / totalSpaces);
        for (int i = 0; i < 6; i++) {
            int variance = (int) (Math.random() * 10) - 5;
            spaceTrendData[i] = Math.max(30, Math.min(100, currentUsageRate + variance - (5 - i) * 2));
        }

        // Enterprise growth - simulate 6 months of new enterprises
        int currentCount = parkQueryMapper.countEnterprises();
        for (int i = 5; i >= 0; i--) {
            int monthlyNew = (int) (Math.random() * 5) + 2;
            currentCount -= monthlyNew;
            enterpriseGrowthData[5 - i] = monthlyNew;
        }

        return new DashboardChartDataResponse(
            spaceTrendData,
            enterpriseGrowthData,
            repairTypeDistribution,
            parkingUsageRate
        );
    }

    // ==================== 企业管理相关 ====================

    /**
     * 分页查询企业列表
     * @param keyword 搜索关键字
     * @param status 企业状态筛选
     * @param page 页码
     * @param pageSize 每页记录数
     * @return 分页后的企业列表
     */
    public PageResponse<EnterpriseItem> listEnterprises(String keyword, String status, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        List<EnterpriseItem> records = parkQueryMapper.listEnterprises(keyword, status, offset, pageSize);
        long total = parkQueryMapper.countEnterprisesByFilter(keyword, status);
        return PageResponse.of(records, total, page, pageSize);
    }

    /**
     * 根据ID获取企业详情
     * @param id 企业ID
     * @return 企业信息
     */
    public EnterpriseItem getEnterprise(long id) {
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 创建新企业
     * @param request 企业信息请求
     * @return 创建后的企业信息
     */
    @Transactional
    public EnterpriseItem createEnterprise(EnterpriseUpsertRequest request) {
        validateEnterpriseName(request.name(), null);
        long id = parkQueryMapper.nextEnterpriseId();
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        parkQueryMapper.insertEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 更新企业信息
     * @param id 企业ID
     * @param request 新的企业信息
     * @return 更新后的企业信息
     */
    @Transactional
    public EnterpriseItem updateEnterprise(long id, EnterpriseUpsertRequest request) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        validateEnterpriseName(request.name(), id);
        EnterpriseItem enterpriseItem = new EnterpriseItem(
            id,
            request.name().trim(),
            request.industry().trim(),
            request.scale().trim(),
            request.scaleValue(),
            request.contact().trim(),
            request.phone().trim(),
            request.status().trim(),
            request.entryDate().trim()
        );
        parkQueryMapper.updateEnterprise(enterpriseItem);
        return parkQueryMapper.getEnterprise(id);
    }

    /**
     * 删除企业
     * @param id 企业ID
     */
    @Transactional
    public void deleteEnterprise(long id) {
        EnterpriseItem current = parkQueryMapper.getEnterprise(id);
        if (current == null) {
            throw new IllegalArgumentException("企业不存在");
        }
        int contractCount = parkQueryMapper.countContractsByEnterpriseId(id);
        int spaceCount = parkQueryMapper.countSpacesByEnterpriseId(id);
        int parkingCount = parkQueryMapper.countParkingByEnterpriseId(id);
        if (contractCount > 0 || spaceCount > 0 || parkingCount > 0) {
            throw new IllegalArgumentException("该企业存在关联合同、场地或车位数据，不能直接删除");
        }
        parkQueryMapper.deleteEnterprise(id);
    }

    // ==================== 场地管理相关 ====================

    /**
     * 分页查询场地列表
     * @param building 楼栋筛选
     * @param keyword 搜索关键字
     * @return 分页后的场地列表
     */
    public PageResponse<SpaceItem> listSpaces(String building, String keyword) {
        return PageResponse.of(parkQueryMapper.listSpaces(building, keyword));
    }

    /**
     * 根据ID获取场地详情
     * @param id 场地ID
     * @return 场地信息
     */
    public SpaceItem getSpace(long id) {
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 创建新场地
     * @param request 场地信息请求
     * @return 创建后的场地信息
     */
    @Transactional
    public SpaceItem createSpace(SpaceUpsertRequest request) {
        validateSpaceCode(request.code(), null);
        Long enterpriseId = normalizeEnterpriseId(request.enterpriseId(), request.status());
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        long id = parkQueryMapper.nextSpaceId();
        parkQueryMapper.insertSpace(
            id, request.code().trim(), request.name().trim(), request.location().trim(),
            request.building().trim(), request.floor(), request.area(), request.capacity(),
            request.status().trim(), enterpriseId, enterpriseName
        );
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 更新场地信息
     * @param id 场地ID
     * @param request 新的场地信息
     * @return 更新后的场地信息
     */
    @Transactional
    public SpaceItem updateSpace(long id, SpaceUpsertRequest request) {
        SpaceItem current = parkQueryMapper.getSpace(id);
        if (current == null) {
            throw new IllegalArgumentException("场地不存在");
        }
        validateSpaceCode(request.code(), id);
        Long enterpriseId = normalizeEnterpriseId(request.enterpriseId(), request.status());
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        parkQueryMapper.updateSpace(
            id, request.code().trim(), request.name().trim(), request.location().trim(),
            request.building().trim(), request.floor(), request.area(), request.capacity(),
            request.status().trim(), enterpriseId, enterpriseName
        );
        return parkQueryMapper.getSpace(id);
    }

    /**
     * 删除场地
     * @param id 场地ID
     */
    @Transactional
    public void deleteSpace(long id) {
        SpaceItem current = parkQueryMapper.getSpace(id);
        if (current == null) {
            throw new IllegalArgumentException("场地不存在");
        }
        parkQueryMapper.deleteSpace(id);
    }

    // ==================== 入驻申请相关 ====================

    /**
     * 分页查询入驻申请列表
     * @param status 申请状态筛选
     * @return 分页后的申请列表
     */
    public PageResponse<ApplyItem> listApplies(String status) {
        return PageResponse.of(parkQueryMapper.listApplies(status));
    }

    /**
     * 根据ID获取申请详情
     * @param id 申请ID
     * @return 申请信息
     */
    public ApplyItem getApply(long id) {
        return parkQueryMapper.getApply(id);
    }

    /**
     * 创建新的入驻申请
     * @param request 申请信息请求
     * @return 创建后的申请信息
     */
    @Transactional
    public ApplyItem createApply(ApplyUpsertRequest request) {
        long id = parkQueryMapper.nextApplyId();
        String applyNo = "SQ" + request.applyDate().replace("-", "") + String.format("%04d", id);
        parkQueryMapper.insertApply(
            id, applyNo, request.name().trim(), request.contact().trim(),
            request.phone().trim(), request.applyDate().trim(), request.status().trim(), blankToNull(request.reason())
        );
        return parkQueryMapper.getApply(id);
    }

    /**
     * 更新入驻申请
     * @param id 申请ID
     * @param request 新的申请信息
     * @return 更新后的申请信息
     */
    @Transactional
    public ApplyItem updateApply(long id, ApplyUpsertRequest request) {
        ApplyItem current = parkQueryMapper.getApply(id);
        if (current == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        parkQueryMapper.updateApply(
            id, request.name().trim(), request.contact().trim(),
            request.phone().trim(), request.applyDate().trim(), request.status().trim(), blankToNull(request.reason())
        );
        return parkQueryMapper.getApply(id);
    }

    /**
     * 删除入驻申请
     * @param id 申请ID
     */
    @Transactional
    public void deleteApply(long id) {
        ApplyItem current = parkQueryMapper.getApply(id);
        if (current == null) {
            throw new IllegalArgumentException("入驻申请不存在");
        }
        parkQueryMapper.deleteApply(id);
    }

    // ==================== 合同管理相关 ====================

    /**
     * 分页查询合同列表
     * @param keyword 搜索关键字
     * @param status 合同状态筛选
     * @param type 合同类型筛选
     * @return 分页后的合同列表
     */
    public PageResponse<ContractItem> listContracts(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listContracts(keyword, status, type));
    }

    /**
     * 根据ID获取合同详情
     * @param id 合同ID
     * @return 合同信息
     */
    public ContractItem getContract(long id) {
        return parkQueryMapper.getContract(id);
    }

    /**
     * 创建新合同
     * @param request 合同信息请求
     * @return 创建后的合同信息
     */
    @Transactional
    public ContractItem createContract(ContractUpsertRequest request) {
        validateContractNo(request.contractNo(), null);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        long id = parkQueryMapper.nextContractId();
        parkQueryMapper.insertContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    /**
     * 更新合同信息
     * @param id 合同ID
     * @param request 新的合同信息
     * @return 更新后的合同信息
     */
    @Transactional
    public ContractItem updateContract(long id, ContractUpsertRequest request) {
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        validateContractNo(request.contractNo(), id);
        String enterpriseName = requireEnterpriseName(request.enterpriseId());
        parkQueryMapper.updateContract(
            id, request.contractNo().trim(), request.enterpriseId(), enterpriseName,
            request.contractType().trim(), request.signingDate().trim(),
            request.expireDate().trim(), request.status().trim(), request.amount()
        );
        return parkQueryMapper.getContract(id);
    }

    /**
     * 删除合同
     * @param id 合同ID
     */
    @Transactional
    public void deleteContract(long id) {
        ContractItem current = parkQueryMapper.getContract(id);
        if (current == null) {
            throw new IllegalArgumentException("合同不存在");
        }
        parkQueryMapper.deleteContract(id);
    }

    // ==================== 车位管理相关 ====================

    /**
     * 分页查询车位列表
     * @param area 区域筛选
     * @param keyword 搜索关键字
     * @return 分页后的车位列表
     */
    public PageResponse<ParkingSpaceItem> listParking(String area, String keyword) {
        return PageResponse.of(parkQueryMapper.listParking(area, keyword));
    }

    /**
     * 根据ID获取车位详情
     * @param id 车位ID
     * @return 车位信息
     */
    public ParkingSpaceItem getParking(long id) {
        return parkQueryMapper.getParking(id);
    }

    /**
     * 创建新车位
     * @param request 车位信息请求
     * @return 创建后的车位信息
     */
    @Transactional
    public ParkingSpaceItem createParking(ParkingUpsertRequest request) {
        validateParkingSpaceNo(request.spaceNo(), null);
        Long enterpriseId = request.enterpriseId();
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        String plateNo = blankToNull(request.plate());
        String ownerName = blankToNull(request.ownerName());
        long id = parkQueryMapper.nextParkingId();
        parkQueryMapper.insertParking(
            id, request.spaceNo().trim(), request.location().trim(), request.areaCode().trim(),
            plateNo, enterpriseId, enterpriseName, ownerName, request.status().trim()
        );
        return parkQueryMapper.getParking(id);
    }

    /**
     * 更新车位信息
     * @param id 车位ID
     * @param request 新的车位信息
     * @return 更新后的车位信息
     */
    @Transactional
    public ParkingSpaceItem updateParking(long id, ParkingUpsertRequest request) {
        ParkingSpaceItem current = parkQueryMapper.getParking(id);
        if (current == null) {
            throw new IllegalArgumentException("车位不存在");
        }
        validateParkingSpaceNo(request.spaceNo(), id);
        Long enterpriseId = request.enterpriseId();
        String enterpriseName = enterpriseId == null ? null : requireEnterpriseName(enterpriseId);
        String plateNo = blankToNull(request.plate());
        String ownerName = blankToNull(request.ownerName());
        parkQueryMapper.updateParking(
            id, request.spaceNo().trim(), request.location().trim(), request.areaCode().trim(),
            plateNo, enterpriseId, enterpriseName, ownerName, request.status().trim()
        );
        return parkQueryMapper.getParking(id);
    }

    /**
     * 删除车位
     * @param id 车位ID
     */
    @Transactional
    public void deleteParking(long id) {
        ParkingSpaceItem current = parkQueryMapper.getParking(id);
        if (current == null) {
            throw new IllegalArgumentException("车位不存在");
        }
        parkQueryMapper.deleteParking(id);
    }

    // ==================== 报修管理相关 ====================

    /**
     * 分页查询报修记录列表
     * @param keyword 搜索关键字
     * @param status 报修状态筛选
     * @param type 报修类型筛选
     * @return 分页后的报修记录列表
     */
    public PageResponse<RepairItem> listRepairs(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listRepairs(keyword, status, type));
    }

    /**
     * 根据ID获取报修详情
     * @param id 报修ID
     * @return 报修记录
     */
    public RepairItem getRepair(long id) {
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 创建新的报修记录
     * @param request 报修信息请求
     * @return 创建后的报修记录
     */
    @Transactional
    public RepairItem createRepair(RepairUpsertRequest request) {
        long id = parkQueryMapper.nextRepairId();
        String repairNo = "BX" + request.submitTime().replace("-", "").replace(":", "").replace(" ", "").substring(0, 8) + String.format("%04d", id);
        parkQueryMapper.insertRepair(
            id, repairNo, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress(),
            blankToNull(request.enterpriseName())
        );
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 更新报修记录
     * @param id 报修ID
     * @param request 新的报修信息
     * @return 更新后的报修记录
     */
    @Transactional
    public RepairItem updateRepair(long id, RepairUpsertRequest request) {
        RepairItem current = parkQueryMapper.getRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.updateRepair(
            id, request.type().trim(), request.content().trim(),
            request.reporter().trim(), request.phone().trim(), request.submitTime().trim(),
            request.status().trim(), blankToNull(request.handler()), request.progress() == null ? 0 : request.progress()
        );
        return parkQueryMapper.getRepair(id);
    }

    /**
     * 删除报修记录
     * @param id 报修ID
     */
    @Transactional
    public void deleteRepair(long id) {
        RepairItem current = parkQueryMapper.getRepair(id);
        if (current == null) {
            throw new IllegalArgumentException("报修记录不存在");
        }
        parkQueryMapper.deleteRepair(id);
    }

    // ==================== 公告管理相关 ====================

    /**
     * 分页查询公告列表
     * @param range 公告范围筛选
     * @return 分页后的公告列表
     */
    public PageResponse<NoticeItem> listNotices(String range) {
        return PageResponse.of(parkQueryMapper.listNotices(range));
    }

    /**
     * 根据ID获取公告详情
     * @param id 公告ID
     * @return 公告信息
     */
    public NoticeItem getNotice(long id) {
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 创建新公告
     * @param request 公告信息请求
     * @return 创建后的公告信息
     */
    @Transactional
    public NoticeItem createNotice(NoticeUpsertRequest request) {
        long id = parkQueryMapper.nextNoticeId();
        parkQueryMapper.insertNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 更新公告
     * @param id 公告ID
     * @param request 新的公告信息
     * @return 更新后的公告信息
     */
    @Transactional
    public NoticeItem updateNotice(long id, NoticeUpsertRequest request) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.updateNotice(
            id, request.title().trim(), request.type().trim(), request.content().trim(),
            request.status().trim(), normalizeNoticePublishTime(request.publishDate()),
            request.publishDate().trim(), request.publisher().trim(), request.views() == null ? 0 : request.views()
        );
        return parkQueryMapper.getNotice(id);
    }

    /**
     * 删除公告
     * @param id 公告ID
     */
    @Transactional
    public void deleteNotice(long id) {
        NoticeItem current = parkQueryMapper.getNotice(id);
        if (current == null) {
            throw new IllegalArgumentException("公告不存在");
        }
        parkQueryMapper.deleteNotice(id);
    }

    // ==================== 管理员管理相关 ====================

    /**
     * 分页查询管理员列表
     * @param keyword 搜索关键字
     * @param role 角色筛选
     * @param department 部门筛选
     * @return 分页后的管理员列表
     */
    public PageResponse<AdminItem> listAdmins(String keyword, String role, String department) {
        return PageResponse.of(parkQueryMapper.listAdmins(keyword, role, department));
    }

    /**
     * 根据ID获取管理员详情
     * @param id 管理员ID
     * @return 管理员信息
     */
    public AdminItem getAdmin(long id) {
        return parkQueryMapper.getAdmin(id);
    }

    /**
     * 创建新管理员
     * @param request 管理员信息请求
     * @return 创建后的管理员信息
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
     * @param id 管理员ID
     * @param request 新的管理员信息
     * @return 更新后的管理员信息
     */
    @Transactional
    public AdminItem updateAdmin(long id, AdminUpsertRequest request) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        validateAdminAccount(request.account(), id);
        parkQueryMapper.updateAdmin(
            id, request.account().trim(), request.name().trim(),
            request.role().trim(), request.department().trim(), request.phone().trim(), request.status().trim()
        );
        if (request.password() != null && !request.password().isBlank()) {
            parkQueryMapper.updateAdminPassword(id, passwordHasher.hash(normalizePassword(request.password(), false)));
        }
        return parkQueryMapper.getAdmin(id);
    }

    /**
     * 删除管理员
     * @param id 管理员ID
     */
    @Transactional
    public void deleteAdmin(long id) {
        AdminItem current = parkQueryMapper.getAdmin(id);
        if (current == null) {
            throw new IllegalArgumentException("管理员不存在");
        }
        parkQueryMapper.deleteAdmin(id);
    }

    // ==================== 反馈管理相关 ====================

    /**
     * 分页查询反馈列表
     * @param keyword 搜索关键字
     * @param status 反馈状态筛选
     * @param type 反馈类型筛选
     * @return 分页后的反馈列表
     */
    public PageResponse<FeedbackItem> listFeedbacks(String keyword, String status, String type) {
        return PageResponse.of(parkQueryMapper.listFeedbacks(keyword, status, type));
    }

    /**
     * 根据ID获取反馈详情
     * @param id 反馈ID
     * @return 反馈信息
     */
    public FeedbackItem getFeedback(String id) {
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 创建新的反馈记录
     * @param request 反馈信息请求
     * @return 创建后的反馈记录
     */
    @Transactional
    public FeedbackItem createFeedback(FeedbackUpsertRequest request) {
        String id = nextFeedbackId(request.submitTime());
        parkQueryMapper.insertFeedback(
            id, request.userName().trim(), request.type().trim(), request.content().trim(),
            request.submitTime().trim(), request.status().trim(), normalizeProcessTime(request.processTime(), request.status())
        );
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 更新反馈记录
     * @param id 反馈ID
     * @param request 新的反馈信息
     * @return 更新后的反馈记录
     */
    @Transactional
    public FeedbackItem updateFeedback(String id, FeedbackUpsertRequest request) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        parkQueryMapper.updateFeedback(
            id, request.userName().trim(), request.type().trim(), request.content().trim(),
            request.submitTime().trim(), request.status().trim(), normalizeProcessTime(request.processTime(), request.status())
        );
        return parkQueryMapper.getFeedback(id);
    }

    /**
     * 删除反馈记录
     * @param id 反馈ID
     */
    @Transactional
    public void deleteFeedback(String id) {
        FeedbackItem current = parkQueryMapper.getFeedback(id);
        if (current == null) {
            throw new IllegalArgumentException("反馈记录不存在");
        }
        parkQueryMapper.deleteFeedback(id);
    }

    // ==================== 私有辅助方法 ====================

    private void validateEnterpriseName(String enterpriseName, Long excludeId) {
        if (parkQueryMapper.countEnterpriseByName(enterpriseName.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("企业名称已存在");
        }
    }

    private void validateContractNo(String contractNo, Long excludeId) {
        if (parkQueryMapper.countContractByNo(contractNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("合同编号已存在");
        }
    }

    private void validateSpaceCode(String code, Long excludeId) {
        if (parkQueryMapper.countSpaceByCode(code.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("场地编号已存在");
        }
    }

    private void validateParkingSpaceNo(String spaceNo, Long excludeId) {
        if (parkQueryMapper.countParkingBySpaceNo(spaceNo.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("车位编号已存在");
        }
    }

    private void validateAdminAccount(String account, Long excludeId) {
        if (parkQueryMapper.countAdminByAccount(account.trim(), excludeId) > 0) {
            throw new IllegalArgumentException("管理员账号已存在");
        }
    }

    private String requireEnterpriseName(long enterpriseId) {
        String enterpriseName = parkQueryMapper.findEnterpriseNameById(enterpriseId);
        if (enterpriseName == null || enterpriseName.isBlank()) {
            throw new IllegalArgumentException("关联企业不存在");
        }
        return enterpriseName;
    }

    private Long normalizeEnterpriseId(Long enterpriseId, String status) {
        if ("reserved".equalsIgnoreCase(status) || "in-use".equalsIgnoreCase(status)) {
            if (enterpriseId == null || enterpriseId <= 0) {
                throw new IllegalArgumentException("当前状态必须选择关联企业");
            }
            return enterpriseId;
        }
        return null;
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String normalizePassword(String password, boolean required) {
        if (password == null || password.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("密码不能为空");
            }
            return null;
        }
        return password.trim();
    }

    private String normalizeNoticePublishTime(String publishDate) {
        return publishDate.trim() + " 09:00";
    }

    private Integer normalizeProcessTime(Integer processTime, String status) {
        if ("pending".equalsIgnoreCase(status)) {
            return 0;
        }
        return processTime == null ? 0 : processTime;
    }

    private String nextFeedbackId(String submitTime) {
        String datePart = submitTime.replace("-", "").replace(":", "").replace(" ", "").substring(0, 8);
        return "FB" + datePart + String.format("%04d", parkQueryMapper.nextFeedbackSequence());
    }
}

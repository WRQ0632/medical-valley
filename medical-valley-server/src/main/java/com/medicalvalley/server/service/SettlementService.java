package com.medicalvalley.server.service;

import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.PasswordHasher;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettlementService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final ApplyService applyService;
    private final RepairService repairService;
    private final Map<String, SettlementSession> sessions = new ConcurrentHashMap<>();

    public SettlementService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher, ApplyService applyService, RepairService repairService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.applyService = applyService;
        this.repairService = repairService;
    }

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
        sessions.put(token, new SettlementSession(user, System.currentTimeMillis() + 8L * 60 * 60 * 1000));

        return new SettlementLoginResponse(token, user, null);
    }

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
        sessions.put(token, new SettlementSession(user, System.currentTimeMillis() + 8L * 60 * 60 * 1000));

        return new SettlementLoginResponse(token, user, enterpriseUser.applyId());
    }

    public SettlementAuthUser getCurrentUser(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        SettlementSession session = sessions.get(token);
        if (session == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        if (session.isExpired()) {
            sessions.remove(token);
            throw new IllegalArgumentException("登录已过期，请重新登录");
        }
        return session.user();
    }

    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessions.remove(token);
        }
    }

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

    public PageResponse<SettlementApplyItem> listApplies(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }

        List<SettlementApplyItem> records = parkQueryMapper.listSettlementApplies(currentUser.enterpriseUserId());
        return PageResponse.of(records);
    }

    // ==================== 合同相关 ====================

    public List<SettlementContractItem> listContracts(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementContracts(currentUser.enterpriseName());
    }

    // ==================== 报修相关 ====================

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

    public List<SettlementRepairItem> listRepairs(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementRepairs(currentUser.enterpriseName());
    }

    // ==================== 公告相关 ====================

    public List<SettlementNoticeItem> listNotices(String token) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        if (currentUser == null) {
            throw new IllegalArgumentException("请先登录");
        }
        return parkQueryMapper.listSettlementNotices();
    }

    public record SettlementSession(SettlementAuthUser user, long expireTime) {
        public boolean isExpired() {
            return System.currentTimeMillis() > expireTime;
        }
    }
}

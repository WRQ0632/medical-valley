package com.medicalvalley.server.service;

import com.medicalvalley.server.security.NewPasswordPolicy;
import com.medicalvalley.server.security.CredentialRejectedException;
import com.medicalvalley.server.security.AuthenticationAttempt;
import com.medicalvalley.server.security.AuthenticationComputation;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 企业端账号注册、登录、会话校验与密码维护。 */
@Service
public class SettlementAuthService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final SessionService sessionService;

    public SettlementAuthService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher,
                                 SessionService sessionService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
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
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.REGISTER)
    public SettlementLoginResponse register(SettlementRegisterRequest request) {
        String account = request.account().trim();
        String password = NewPasswordPolicy.require(request.password(), account);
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
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.ENTERPRISE_LOGIN)
    public SettlementLoginResponse login(SettlementLoginRequest request) {
        String account = request.account().trim();
        String password = request.password();

        EnterpriseUserItem enterpriseUser = parkQueryMapper.lockEnterpriseUserByAccount(account);
        if (enterpriseUser == null) {
            throw new CredentialRejectedException("账号或密码错误");
        }
        if (!passwordHasher.matches(password, enterpriseUser.passwordHash())) {
            throw new CredentialRejectedException("账号或密码错误");
        }
        if (!("active".equalsIgnoreCase(enterpriseUser.status()) || "pending".equalsIgnoreCase(enterpriseUser.status()))) {
            throw new CredentialRejectedException("账号已被禁用");
        }

        // 明文或旧格式密码在登录成功时自动升级为 PBKDF2 哈希
        if (passwordHasher.needsUpgrade(enterpriseUser.passwordHash())) {
            parkQueryMapper.updateEnterpriseUserPassword(enterpriseUser.id(), passwordHasher.hash(password));
        }

        String token = "settlement-" + UUID.randomUUID();
        parkQueryMapper.updateEnterpriseUserLastLogin(enterpriseUser.id());
        SettlementAuthUser user = new SettlementAuthUser(account, enterpriseUser.enterpriseName(), enterpriseUser.id(), parkQueryMapper.isEnterprisePasswordChangeRequired(enterpriseUser.id()));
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
            throw new SettlementAccountDisabledException();
        }
        return new SettlementAuthUser(current.account(), current.enterpriseName(), current.id(), parkQueryMapper.isEnterprisePasswordChangeRequired(current.id()));
    }

    /** 返回原始会话用户，供需先锁数据库账号的事务流程继续校验最新状态。 */
    SettlementAuthUser getSessionUser(String token) {
        return sessionService.getSettlementUser(token);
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
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.CHANGE_PASSWORD)
    public void changePassword(String token, SettlementPasswordUpdateRequest request) {
        SettlementAuthUser currentUser = getCurrentUser(token);
        NewPasswordPolicy.require(request.newPassword(), currentUser.account());
        EnterpriseUserItem enterpriseUser = parkQueryMapper.lockEnterpriseUser(currentUser.enterpriseUserId());
        if (enterpriseUser == null || !("active".equals(enterpriseUser.status()) || "pending".equals(enterpriseUser.status()))
            || !sessionService.lockValidSession(token, "settlement", currentUser.enterpriseUserId())) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        if (!passwordHasher.matches(request.oldPassword(), enterpriseUser.passwordHash())) {
            throw new CredentialRejectedException("原密码错误");
        }
        String next = NewPasswordPolicy.require(request.newPassword(), enterpriseUser.account());
        if (passwordHasher.matches(next, enterpriseUser.passwordHash())) throw new IllegalArgumentException("新密码不能与原密码相同");
        parkQueryMapper.updateEnterpriseUserPassword(enterpriseUser.id(), passwordHasher.hash(next));
        parkQueryMapper.setEnterprisePasswordChangeRequired(enterpriseUser.id(), false);
        sessionService.removeOtherSettlementSessions(enterpriseUser.id(), token);
    }

}

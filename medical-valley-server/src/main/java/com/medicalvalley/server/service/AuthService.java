package com.medicalvalley.server.service;

import com.medicalvalley.server.security.CredentialRejectedException;
import com.medicalvalley.server.security.AuthenticationAttempt;
import com.medicalvalley.server.security.AuthenticationComputation;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AdminAuthRecord;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.auth.LoginResponse;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.service.session.SessionService;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 管理员认证服务
 * 提供管理员用户的登录、登出和当前用户获取等功能
 */
@Service
public class AuthService {

    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final SessionService sessionService;

    public AuthService(ParkQueryMapper parkQueryMapper, PasswordHasher passwordHasher, SessionService sessionService) {
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.sessionService = sessionService;
    }

    /**
     * 管理员登录
     * 验证账号密码，成功后创建会话并返回登录凭证。
     * 全程持有账号行锁并与改密共用，保证密码校验、会话签发与改密撤销串行；
     * 密码保留原文比对（不做 trim），与注册/改密的存储口径一致。
     *
     * @param request 登录请求，包含用户名和密码
     * @return 登录响应，包含token和用户信息
     * @throws IllegalArgumentException 账号不存在、密码错误或账号被禁用时抛出
     */
    @Transactional
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.ADMIN_LOGIN)
    public LoginResponse login(LoginRequest request) {
        String username = request.username().trim();
        String rawPassword = request.password();
        AdminAuthRecord admin = parkQueryMapper.lockAdminAuthByAccount(username);
        if (admin == null || !"enabled".equalsIgnoreCase(admin.status())) {
            throw new CredentialRejectedException("账号或密码错误，或当前账号已被禁用");
        }
        if (!passwordHasher.matches(rawPassword, admin.passwordHash())) {
            throw new CredentialRejectedException("账号或密码错误，或当前账号已被禁用");
        }
        if (passwordHasher.needsUpgrade(admin.passwordHash())) {
            parkQueryMapper.updateAdminPassword(admin.id(), passwordHasher.hash(rawPassword));
        }

        String token = "park-" + UUID.randomUUID();
        parkQueryMapper.updateAdminLastLogin(admin.id());
        AuthUser user = new AuthUser(admin.name(), admin.role(), admin.id(), parkQueryMapper.isAdminPasswordChangeRequired(admin.id()));
        sessionService.saveAdminSession(token, user);
        return new LoginResponse(token, user);
    }

    /**
     * 获取当前登录用户
     * 根据token获取已认证的用户信息
     *
     * @param token 登录凭证
     * @return 当前登录用户信息
     * @throws IllegalArgumentException 未登录或登录已过期时抛出
     */
    public AuthUser getCurrentUser(String token) {
        return requireCurrentUser(token);
    }

    /**
     * 要求当前用户（强制认证）
     * 验证token并返回用户信息，如果未登录则抛出异常
     *
     * @param token 登录凭证
     * @return 当前登录用户信息
     * @throws IllegalArgumentException 未登录或登录已过期时抛出
     */
    public AuthUser requireCurrentUser(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        AuthUser user = sessionService.getAdminUser(token);
        if (user == null || user.userId() == null) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        var admin = parkQueryMapper.getAdmin(user.userId());
        if (admin == null || !"enabled".equalsIgnoreCase(admin.status())) {
            sessionService.removeAdminSession(token);
            throw new IllegalArgumentException("账号已停用，请重新登录");
        }
        return new AuthUser(admin.name(), admin.role(), admin.id(), parkQueryMapper.isAdminPasswordChangeRequired(admin.id()));
    }

    /** 自己改密无需admin:update；锁序沿用管理员写入互斥行→账号→会话。 */
    @Transactional
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.ADMIN_CHANGE_PASSWORD)
    public void changePassword(String token, com.medicalvalley.server.modules.settlement.SettlementPasswordUpdateRequest request) {
        AuthUser session = sessionService.getAdminUser(token);
        if (session == null || session.userId() == null) throw new IllegalArgumentException("未登录或登录已过期");
        parkQueryMapper.lockAdminMutations();
        AdminAuthRecord account = parkQueryMapper.lockAdminAuthById(session.userId());
        if (account == null || !"enabled".equalsIgnoreCase(account.status())
            || !sessionService.lockValidSession(token, "park", account.id())) {
            throw new IllegalArgumentException("未登录或登录已过期");
        }
        String next = com.medicalvalley.server.security.NewPasswordPolicy.require(request.newPassword(), account.account());
        if (!passwordHasher.matches(request.oldPassword(), account.passwordHash())) throw new CredentialRejectedException("原密码错误");
        if (passwordHasher.matches(next, account.passwordHash())) throw new IllegalArgumentException("新密码不能与原密码相同");
        parkQueryMapper.updateAdminPassword(account.id(), passwordHasher.hash(next));
        parkQueryMapper.setAdminPasswordChangeRequired(account.id(), false);
        sessionService.removeOtherAdminSessions(account.id(), null);
    }

    /**
     * 管理员登出
     * 根据token销毁当前会话
     *
     * @param token 登录凭证
     */
    public void logout(String token) {
        if (token != null && !token.isBlank()) {
            sessionService.removeAdminSession(token);
        }
    }
}

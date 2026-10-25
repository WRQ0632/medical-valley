package com.medicalvalley.server.service;

import com.medicalvalley.server.security.NewPasswordPolicy;
import com.medicalvalley.server.security.AuthenticationAttempt;
import com.medicalvalley.server.security.AuthenticationComputation;
import com.medicalvalley.server.mapper.EnterpriseVerificationMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.security.PasswordHasher;
import com.medicalvalley.server.security.UserContext;
import com.medicalvalley.server.service.session.SessionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 由园区管理员人工重置企业端账号密码。 */
@Service
public class EnterpriseAccountPasswordService {

    private final EnterpriseVerificationMapper accounts;
    private final ParkQueryMapper parkQueryMapper;
    private final PasswordHasher passwordHasher;
    private final SessionService sessionService;

    public EnterpriseAccountPasswordService(EnterpriseVerificationMapper accounts, ParkQueryMapper parkQueryMapper,
                                            PasswordHasher passwordHasher, SessionService sessionService) {
        this.accounts = accounts;
        this.parkQueryMapper = parkQueryMapper;
        this.passwordHasher = passwordHasher;
        this.sessionService = sessionService;
    }

    /** 校验管理员权限后重置企业账号密码，并撤销该账号的全部会话。
     * @param id 企业用户 ID
     * @param newPassword 新密码
     */
    @Transactional
    @AuthenticationComputation
    @AuthenticationAttempt(AuthenticationAttempt.Operation.RESET_ENTERPRISE)
    public void updateEnterpriseAccountPassword(long id, String newPassword) {
        AuthUser operator = currentOperator();
        if (id <= 0) {
            throw new IllegalArgumentException("账号 ID 不合法");
        }
        NewPasswordPolicy.require(newPassword, null);
        EnterpriseVerificationMapper.State account = accounts.lock(id);
        if (account == null) {
            throw new IllegalArgumentException("企业账号不存在");
        }
        if (!"active".equals(account.status()) && !"pending".equals(account.status())) {
            throw new IllegalArgumentException("已禁用账号不能重置密码");
        }
        NewPasswordPolicy.require(newPassword, account.account());
        parkQueryMapper.updateEnterpriseUserPassword(id, passwordHasher.hash(newPassword));
        parkQueryMapper.setEnterprisePasswordChangeRequired(id, true);
        sessionService.removeOtherSettlementSessions(id, null);
    }

    private AuthUser currentOperator() {
        Object value = UserContext.getCurrentUser();
        if (!(value instanceof AuthUser user) || user.userId() == null
            || !user.permissions().contains("apply:update")) {
            throw new SecurityException("没有重置企业账号密码的权限");
        }
        return user;
    }
}

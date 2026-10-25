package com.medicalvalley.server.security;

import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.SettlementAuthService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 窗口在计算名额内、事务外（身份读取也受计算准入保护）；内部按类型结算，不根据对外错误文案猜测失败原因。 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class AuthenticationAttemptAspect {
    private final ObjectProvider<com.medicalvalley.server.service.AuthService> admin;
    private final AuthenticationAttemptLimiter limiter;
    private final AuthenticationSource source;
    private final ObjectProvider<SettlementAuthService> settlement;
    public AuthenticationAttemptAspect(AuthenticationAttemptLimiter limiter, AuthenticationSource source,
                                       ObjectProvider<SettlementAuthService> settlement,
                                       ObjectProvider<com.medicalvalley.server.service.AuthService> admin) {
        this.limiter=limiter; this.source=source; this.settlement=settlement; this.admin=admin;
    }
    @Around("@annotation(attempt)")
    public Object protect(ProceedingJoinPoint invocation, AuthenticationAttempt attempt) throws Throwable {
        // 无密码的资料编辑沿用原事务/权限边界，不消耗窗口或计算名额。
        if (attempt.value()==AuthenticationAttempt.Operation.UPDATE_ADMIN) {
            var request=(AdminUpsertRequest)invocation.getArgs()[1];
            if (request.password()==null || request.password().isBlank()) return invocation.proceed();
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("认证窗口入口必须在事务外调用");
        }
        Object[] args=invocation.getArgs();
        AuthenticationAttemptLimiter.Lease lease=null;
        switch (attempt.value()) {
            case ADMIN_CHANGE_PASSWORD -> {
                var current = admin.getObject().requireCurrentUser((String)args[0]);
                var request = (SettlementPasswordUpdateRequest)args[1];
                NewPasswordPolicy.require(request.newPassword(), null);
                lease=limiter.credentials("park-change",source.current(),String.valueOf(current.userId()));
            }
            case ADMIN_LOGIN -> {
                var request=(LoginRequest)args[0];
                lease=limiter.credentials("park",source.current(),AuthenticationAttemptLimiter.accountKey(request.username()));
            }
            case ENTERPRISE_LOGIN -> {
                var request=(SettlementLoginRequest)args[0];
                lease=limiter.credentials("settlement",source.current(),AuthenticationAttemptLimiter.accountKey(request.account()));
            }
            case REGISTER -> {
                var request=(SettlementRegisterRequest)args[0];
                AuthenticationAttemptLimiter.accountKey(request.account());
                NewPasswordPolicy.require(request.password(),request.account());
                limiter.registration(source.current());
            }
            case CHANGE_PASSWORD -> {
                // auth路径在拦截器中放行，不能相信UserContext或请求体ID。按当前token先验证身份。
                var current=settlement.getObject().getCurrentUser((String)args[0]);
                var request=(SettlementPasswordUpdateRequest)args[1];
                NewPasswordPolicy.require(request.newPassword(),current.account());
                lease=limiter.credentials("settlement-change",source.current(),String.valueOf(current.enterpriseUserId()));
            }
            case CREATE_ADMIN, UPDATE_ADMIN -> {
                boolean creating=attempt.value()==AuthenticationAttempt.Operation.CREATE_ADMIN;
                AuthUser operator=operator(creating ? "admin:create" : "admin:update");
                var request=(AdminUpsertRequest)args[creating ? 0 : 1];
                if (creating || (request.password()!=null && !request.password().isBlank())) {
                    NewPasswordPolicy.require(request.password(),request.account());
                    limiter.passwordWrite(operator.userId());
                }
            }
            case RESET_ENTERPRISE -> {
                AuthUser operator=operator("apply:update");
                NewPasswordPolicy.require((String)args[1],null);
                limiter.passwordWrite(operator.userId());
            }
        }
        try {
            return invocation.proceed(); // 包含计算名额及完整提交/回滚；不移动原有账号锁与校验。
        } catch (CredentialRejectedException rejected) {
            if (lease!=null) lease.failure();
            throw rejected;
        } finally {
            if (lease!=null) lease.close();
        }
    }
    private AuthUser operator(String permission) {
        Object current=UserContext.getCurrentUser();
        if (!(current instanceof AuthUser user) || user.userId()==null || !user.permissions().contains(permission)) {
            throw new SecurityException("没有操作权限");
        }
        return user;
    }
}

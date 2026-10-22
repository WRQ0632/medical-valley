package com.medicalvalley.server.security;

import java.util.concurrent.Semaphore;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 名额覆盖完整认证事务（含旧格式升级及会话写入），而非单次 hash 调用。
 * 优先于失败窗口的身份读取及事务 advisor；不等待，避免满载请求占用连接或账号锁。
 * 不保存账号/IP状态，也不替代撞库限流或多实例共享准入。
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 4)
public class AuthenticationComputationAspect {
    private final Semaphore permits;

    public AuthenticationComputationAspect(
            @Value("${app.auth.computation.max-concurrency:2}") int maxConcurrency) {
        if (maxConcurrency < 1 || maxConcurrency > 64) {
            throw new IllegalArgumentException("认证计算并发上限须为 1 到 64");
        }
        permits = new Semaphore(maxConcurrency);
    }

    @Around("@annotation(protection)")
    public Object protect(ProceedingJoinPoint invocation, AuthenticationComputation protection) throws Throwable {
        if (protection.optionalAdminPassword()) {
            var request = (com.medicalvalley.server.modules.admin.AdminUpsertRequest) invocation.getArgs()[1];
            if (request.password() == null || request.password().isBlank()) return invocation.proceed();
        }
        // 禁止未来调用者先打开事务再进入准入层，避免悄然破坏事务外准入约束。
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("认证计算入口必须在事务外调用");
        }
        if (!permits.tryAcquire()) throw new AuthenticationBusyException();
        try {
            return invocation.proceed();
        } finally {
            // proceed 包含事务 advisor 的提交/回滚；异常和 Error 同样归还名额。
            permits.release();
        }
    }
}

package com.medicalvalley.server.common;

import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.security.UserContext;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * 为事务方法记录操作者、资源标识、请求 ID、执行结果和耗时。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Aspect
@Component
public class OperationLogAspect {

    private static final Logger log = LoggerFactory.getLogger(OperationLogAspect.class);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 环绕通知，记录事务性操作的执行日志。
     * 拦截所有带@Transactional注解的方法，记录方法执行开始、成功、失败及耗时信息；
     * 同时补充操作者（来自 UserContext）、资源 ID（首个 Long 参数）与请求关联 ID（MDC requestId），
     * 便于把一次变更追溯到具体的人和请求。
     * @param point 切点
     * @return 方法执行结果
     * @throws Throwable 方法执行抛出的异常
     */
    @Around("@annotation(org.springframework.transaction.annotation.Transactional)")
    public Object logOperation(ProceedingJoinPoint point) throws Throwable {
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        String className = point.getTarget().getClass().getSimpleName();
        String methodName = method.getName();
        String operation = getOperationName(method);
        String operator = currentOperator();
        String resourceId = firstLongArgument(point.getArgs());
        String requestId = MDC.get(RequestIdFilter.MDC_KEY) == null ? "-" : MDC.get(RequestIdFilter.MDC_KEY);

        long startTime = System.currentTimeMillis();
        String startTimeStr = LocalDateTime.now().format(FORMATTER);

        log.info("[操作日志] 开始执行: {}.{} | 操作类型: {} | 操作者: {} | 资源ID: {} | 请求ID: {} | 时间: {}",
            className, methodName, operation, operator, resourceId, requestId, startTimeStr);

        try {
            Object result = point.proceed();
            long duration = System.currentTimeMillis() - startTime;
            log.info("[操作日志] 执行成功: {}.{} | 操作类型: {} | 操作者: {} | 资源ID: {} | 请求ID: {} | 耗时: {}ms",
                className, methodName, operation, operator, resourceId, requestId, duration);
            return result;
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("[操作日志] 执行失败: {}.{} | 操作类型: {} | 操作者: {} | 资源ID: {} | 请求ID: {} | 耗时: {}ms | 错误: {}",
                className, methodName, operation, operator, resourceId, requestId, duration, e.getMessage());
            throw e;
        }
    }

    /**
     * 当前操作者描述：管理端为 姓名(角色)#ID，企业端为 账号#ID，无会话时为 anonymous。
     */
    private String currentOperator() {
        Object user = UserContext.getCurrentUser();
        if (user instanceof AuthUser admin) {
            return admin.name() + "(" + admin.role() + ")#" + admin.userId();
        }
        if (user instanceof SettlementAuthUser enterprise) {
            return enterprise.account() + "#" + enterprise.enterpriseUserId();
        }
        return "anonymous";
    }

    /**
     * 取首个 Long 类型参数作为资源 ID（本项目的增删改方法均以 long id 为主要参数）。
     */
    private String firstLongArgument(Object[] args) {
        if (args == null) {
            return "-";
        }
        for (Object arg : args) {
            if (arg instanceof Long id) {
                return String.valueOf(id);
            }
        }
        return "-";
    }

    /**
     * 根据方法名获取操作类型描述。
     * @param method 方法对象
     * @return 操作类型描述（新增、更新、删除、查询等）
     */
    private String getOperationName(Method method) {
        String name = method.getName();
        if (name.startsWith("create") || name.startsWith("insert")) {
            return "新增";
        } else if (name.startsWith("update") || name.startsWith("modify")) {
            return "更新";
        } else if (name.startsWith("delete") || name.startsWith("remove")) {
            return "删除";
        } else if (name.startsWith("get") || name.startsWith("find") || name.startsWith("query")) {
            return "查询";
        } else if (name.startsWith("list")) {
            return "列表查询";
        } else if (name.startsWith("login")) {
            return "登录";
        } else if (name.startsWith("logout")) {
            return "登出";
        }
        return "其他";
    }
}

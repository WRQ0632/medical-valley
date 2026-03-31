package com.medicalvalley.server.security;

import com.medicalvalley.server.modules.auth.AuthUser;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 方法级权限切面。
 * 拦截所有带 @RequirePermission 注解的方法，验证当前用户权限。
 */
@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requirePermission)")
    public void checkPermission(JoinPoint joinPoint, RequirePermission requirePermission) {
        AuthUser user = UserContext.getCurrentUser();
        if (user == null) {
            writeUnauthorized("未登录或登录已过期");
            return;
        }

        String[] requiredPermissions = requirePermission.value().split(",");
        Set<String> userPermissions = user.permissions();

        for (String permission : requiredPermissions) {
            String trimmed = permission.trim();
            if (userPermissions.contains(trimmed)) {
                return; // 有权限，放行
            }
        }

        writeUnauthorized("没有操作权限");
    }

    private void writeUnauthorized(String message) {
        throw new SecurityException(message);
    }
}

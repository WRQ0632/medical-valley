package com.medicalvalley.server.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 方法级权限注解。
 * 标记在 Controller 方法上，指定访问该方法所需的权限。
 * 例如：@RequirePermission("space:create")
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {

    /**
     * 访问该方法所需的权限，多个权限用逗号分隔。
     * 用户拥有其中任意一个即可访问。
     */
    String value();
}

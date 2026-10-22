package com.medicalvalley.server.security;

import java.lang.annotation.*;

/** 密码计算入口：先获取单实例计算名额，再进入原有事务与锁。仅用于 Spring 代理服务方法。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuthenticationComputation {
    /** 管理员资料更新只有携带非空密码时才占用名额。 */
    boolean optionalAdminPassword() default false;
}

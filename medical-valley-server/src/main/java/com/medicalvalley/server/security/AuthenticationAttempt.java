package com.medicalvalley.server.security;

import java.lang.annotation.*;

/** 先做窗口准入，再进入已有计算保护与事务。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuthenticationAttempt {
    Operation value();
    enum Operation { ADMIN_CHANGE_PASSWORD, ADMIN_LOGIN, ENTERPRISE_LOGIN, REGISTER, CHANGE_PASSWORD, CREATE_ADMIN, UPDATE_ADMIN, RESET_ENTERPRISE }
}

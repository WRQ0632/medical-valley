package com.medicalvalley.server.security;

/** 全局认证计算已满；不披露账号是否存在或是否启用。 */
public class AuthenticationBusyException extends RuntimeException {
    public AuthenticationBusyException() { super("认证服务繁忙，请稍后重试"); }
}

package com.medicalvalley.server.security;

/** 受限身份可以改密/退出，不能进入业务。 */
public final class PasswordChangeRequiredException extends SecurityException {
    public static final String CODE = "PASSWORD_CHANGE_REQUIRED";
    public PasswordChangeRequiredException() { super("请先修改登录密码"); }
}

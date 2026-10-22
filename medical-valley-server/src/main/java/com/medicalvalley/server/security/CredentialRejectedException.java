package com.medicalvalley.server.security;

/** 内部凭据拒绝标记；对外沿用原有400和文案，不按异常文本统计密码失败。 */
public class CredentialRejectedException extends IllegalArgumentException {
    public CredentialRejectedException(String message) { super(message); }
}

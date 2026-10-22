package com.medicalvalley.server.security;

/** 窗口拒绝不透露账号存在性或命中的计数维度。 */
public class AuthenticationWindowException extends RuntimeException {
    public static final String CODE = "AUTH_ATTEMPT_LIMITED";
    private final long retryAfterSeconds;
    public AuthenticationWindowException(long retryAfterSeconds) {
        super("认证操作过于频繁，请稍后重试");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
    public long retryAfterSeconds() { return retryAfterSeconds; }
}

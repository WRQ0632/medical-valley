package com.medicalvalley.server.ai.service;

/**
 * AI 请求触发限流或并发门禁时抛出的异常，携带建议重试等待时间。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
public class AiTrafficRejectedException extends RuntimeException {
    private final int retryAfterSeconds;

    /**
     * 创建限流拒绝异常。
     *
     * @param message 面向调用方的拒绝原因
     * @param retryAfterSeconds 建议等待秒数
     */
    public AiTrafficRejectedException(String message, int retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = retryAfterSeconds;
    }

    /** @return 建议客户端等待后再试的秒数。 */
    public int retryAfterSeconds() { return retryAfterSeconds; }
}

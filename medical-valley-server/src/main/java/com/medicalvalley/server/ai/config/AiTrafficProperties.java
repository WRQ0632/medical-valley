package com.medicalvalley.server.ai.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * AI 聊天准入控制配置，限制请求频率、账号并发和进程总并发。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Validated
@ConfigurationProperties(prefix = "app.ai.traffic")
public class AiTrafficProperties {
    /** 每个账号在限流窗口内允许提交的请求数。 */
    @Min(1) @Max(1000) private int requestsPerWindow = 10;
    /** 请求频率统计窗口长度，单位为秒。 */
    @Min(1) @Max(3600) private int windowSeconds = 60;
    /** 单个账号同时允许处理的请求数。 */
    @Min(1) @Max(100) private int perAccountConcurrency = 1;
    /** 当前进程同时允许处理的请求总数。 */
    @Min(1) @Max(1000) private int globalConcurrency = 8;
    /** 限流器保留的账号状态数量上限。 */
    @Min(1) @Max(100000) private int maxTrackedAccounts = 10000;
    public int getRequestsPerWindow() { return requestsPerWindow; }
    public void setRequestsPerWindow(int value) { requestsPerWindow = value; }
    public int getWindowSeconds() { return windowSeconds; }
    public void setWindowSeconds(int value) { windowSeconds = value; }
    public int getPerAccountConcurrency() { return perAccountConcurrency; }
    public void setPerAccountConcurrency(int value) { perAccountConcurrency = value; }
    public int getGlobalConcurrency() { return globalConcurrency; }
    public void setGlobalConcurrency(int value) { globalConcurrency = value; }
    public int getMaxTrackedAccounts() { return maxTrackedAccounts; }
    public void setMaxTrackedAccounts(int value) { maxTrackedAccounts = value; }
}

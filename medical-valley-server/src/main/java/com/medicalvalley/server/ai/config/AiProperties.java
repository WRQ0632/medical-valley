package com.medicalvalley.server.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 模块配置属性类。
 * 配置前缀：app.ai
 */
@org.springframework.validation.annotation.Validated
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    /** AI 总开关，默认关闭；聊天、向量、模型目录及连通性测试的外部访问均受此保护。 */
    private boolean enabled = false;

    /** mock 模式：true 时无论有无模型配置都返回逐字 mock 流式回复，供无模型 Key 环境联调前端 */
    private boolean mock = false;

    /** 向量库序列化文件路径，避免每次重启重算 embedding */
    private String storeFile = "data/ai-embedding-store.ser";

    /** SSE 连接超时时间（毫秒） */
    @jakarta.validation.constraints.Min(1)
    @jakarta.validation.constraints.Max(3600000)
    private long emitterTimeoutMs = 300_000L;

    /**
     * 后台工作超时告警阈值（毫秒）：超时后告警并结束连接，不提前回收准入名额。
     * 保留 hard-request-timeout-ms 配置名以兼容已有部署；必须大于 emitterTimeoutMs。
     */
    @jakarta.validation.constraints.Min(1)
    private long hardRequestTimeoutMs = 900_000L;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isMock() {
        return mock;
    }

    public void setMock(boolean mock) {
        this.mock = mock;
    }

    public boolean isExternalCallsEnabled() { return enabled && !mock; }

    public void requireExternalCalls() {
        if (!isExternalCallsEnabled()) throw new IllegalArgumentException("AI 未启用或处于演示模式，不能访问外部模型服务");
    }

    public String getStoreFile() {
        return storeFile;
    }

    public void setStoreFile(String storeFile) {
        this.storeFile = storeFile;
    }

    public long getEmitterTimeoutMs() {
        return emitterTimeoutMs;
    }

    public void setEmitterTimeoutMs(long emitterTimeoutMs) {
        this.emitterTimeoutMs = emitterTimeoutMs;
    }

    /** 启动校验：后台告警阈值必须在客户端截止时间之后。 */
    @jakarta.validation.constraints.AssertTrue(message = "hard-request-timeout-ms 必须大于 emitter-timeout-ms")
    public boolean isHardTimeoutAfterEmitter() {
        return hardRequestTimeoutMs > emitterTimeoutMs;
    }

    public long getHardRequestTimeoutMs() {
        return hardRequestTimeoutMs;
    }

    public void setHardRequestTimeoutMs(long hardRequestTimeoutMs) {
        this.hardRequestTimeoutMs = hardRequestTimeoutMs;
    }
}

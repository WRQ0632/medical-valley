package com.medicalvalley.server.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 模块配置属性类。
 * 配置前缀：app.ai
 */
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    /** AI 功能总开关：false 时聊天接口直接返回未启用错误事件（AI 模块可拔插） */
    private boolean enabled = true;

    /** mock 模式：true 时无论有无模型配置都返回逐字 mock 流式回复，供无模型 Key 环境联调前端 */
    private boolean mock = false;

    /** 向量库序列化文件路径，避免每次重启重算 embedding */
    private String storeFile = "data/ai-embedding-store.ser";

    /** SSE 连接超时时间（毫秒） */
    private long emitterTimeoutMs = 300_000L;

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
}

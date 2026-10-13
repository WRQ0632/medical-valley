package com.medicalvalley.server.ai.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.ai.traffic")
public class AiTrafficProperties {
    @Min(1) @Max(1000) private int requestsPerWindow = 10;
    @Min(1) @Max(3600) private int windowSeconds = 60;
    @Min(1) @Max(100) private int perAccountConcurrency = 1;
    @Min(1) @Max(1000) private int globalConcurrency = 8;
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

package com.medicalvalley.server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 定时任务配置属性类。
 * 用于配置合同临期阈值天数和工单超时阈值小时数。
 * 配置前缀：app.jobs
 */
@ConfigurationProperties(prefix = "app.jobs")
public class AppJobsProperties {
    private boolean enabled = false;
    private boolean runOnStartup = false;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isRunOnStartup() { return runOnStartup; }
    public void setRunOnStartup(boolean runOnStartup) { this.runOnStartup = runOnStartup; }

    /** 合同到期日前多少天内标记为「即将到期（expiring）」 */
    private int contractExpiringDays = 30;

    /** 工单提交超过多少小时未完成标记为「超时（timeout）」 */
    private int repairTimeoutHours = 48;

    public int getContractExpiringDays() {
        return contractExpiringDays;
    }

    public void setContractExpiringDays(int contractExpiringDays) {
        this.contractExpiringDays = contractExpiringDays;
    }

    public int getRepairTimeoutHours() {
        return repairTimeoutHours;
    }

    public void setRepairTimeoutHours(int repairTimeoutHours) {
        this.repairTimeoutHours = repairTimeoutHours;
    }
}

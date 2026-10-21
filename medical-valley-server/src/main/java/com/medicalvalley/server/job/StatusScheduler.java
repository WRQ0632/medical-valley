package com.medicalvalley.server.job;

import com.medicalvalley.server.config.AppJobsProperties;
import com.medicalvalley.server.mapper.StatusJobMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 状态自动流转定时任务。
 * 合同：到期日已过的置为 expired，到期日在未来阈值天数内的 active 合同置为 expiring，每天 01:17 执行。
 * 工单：提交超过阈值小时数仍未完成（pending/processing）的置为 timeout，每小时第 23 分钟执行。
 * 默认不注册；显式启用作业后，仅 run-on-startup=true 时启动立即执行。
 */
@Component
@ConditionalOnProperty(prefix = "app.jobs", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(AppJobsProperties.class)
public class StatusScheduler implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StatusScheduler.class);

    private final StatusJobMapper statusJobMapper;
    private final AppJobsProperties jobsProperties;
    private final com.medicalvalley.server.service.RepairService repairService;

    /**
     * 构造状态流转定时任务。
     * @param statusJobMapper 状态流转Mapper
     * @param jobsProperties 定时任务配置属性
     * @param repairService 在工单锁与事务内执行超时及轨迹写入的服务
     */
    public StatusScheduler(StatusJobMapper statusJobMapper, AppJobsProperties jobsProperties, com.medicalvalley.server.service.RepairService repairService) {
        this.statusJobMapper = statusJobMapper;
        this.jobsProperties = jobsProperties;
        this.repairService = repairService;
    }

    /**
     * 显式允许时在启动后执行一遍状态流转。
     * @param args 应用启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        if (jobsProperties.isRunOnStartup()) {
            refreshContractStatus();
            refreshRepairStatus();
        }
    }

    /**
     * 合同状态自动流转，每天 01:17 执行。
     */
    @Scheduled(cron = "0 17 1 * * *")
    public void refreshContractStatus() {
        int expired = statusJobMapper.expireContracts();
        int expiring = statusJobMapper.markContractsExpiring(jobsProperties.getContractExpiringDays());
        log.info("[定时任务] 合同状态流转完成: 过期 {} 条, 临期 {} 条（临期阈值 {} 天）",
            expired, expiring, jobsProperties.getContractExpiringDays());
    }

    /**
     * 工单超时状态自动流转，每小时第23分钟执行；委托Service保证状态与轨迹同事务。
     */
    @Scheduled(cron = "0 23 * * * *")
    public void refreshRepairStatus() {
        int timeout = repairService.timeoutRepairOrders(jobsProperties.getRepairTimeoutHours());
        log.info("[定时任务] 工单超时流转完成: 超时 {} 条（超时阈值 {} 小时）",
            timeout, jobsProperties.getRepairTimeoutHours());
    }
}

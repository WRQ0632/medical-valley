package com.medicalvalley.server.config;

import com.medicalvalley.server.job.StatusScheduler;
import com.medicalvalley.server.mapper.StatusJobMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class StatusSchedulerConfigurationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AppJobsProperties.class)
    @Import(StatusScheduler.class)
    static class Probe {}

    private final StatusJobMapper mapper = mock(StatusJobMapper.class);
    private final com.medicalvalley.server.service.RepairService repairs = mock(com.medicalvalley.server.service.RepairService.class);
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(Probe.class).withBean(StatusJobMapper.class, () -> mapper)
        .withBean(com.medicalvalley.server.service.RepairService.class, () -> repairs);

    @Test void missingSwitchDoesNotRegisterAnyStatusJob() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(StatusScheduler.class);
            verifyNoInteractions(mapper, repairs);
        });
    }

    @Test void disabledJobsCannotRunEvenWithStartupRefreshRequested() {
        runner.withPropertyValues("app.jobs.enabled=false", "app.jobs.run-on-startup=true").run(context -> {
            assertThat(context).doesNotHaveBean(StatusScheduler.class);
            verifyNoInteractions(mapper, repairs);
        });
    }

    @Test void enabledJobsDoNotWriteAtStartupUnlessSeparatelyAllowed() {
        runner.withPropertyValues("app.jobs.enabled=true").run(context -> {
            var scheduler = context.getBean(StatusScheduler.class);
            scheduler.run(new DefaultApplicationArguments());
            verifyNoInteractions(mapper, repairs);
            // 定时处理能力仍然可用；仅取消未经允许的启动立即写入。
            scheduler.refreshContractStatus();
            scheduler.refreshRepairStatus();
            verify(mapper).expireContracts();
            verify(mapper).markContractsExpiring(30);
            verify(repairs).timeoutRepairOrders(48);
        });
    }

    @Test void explicitStartupRefreshUsesTheConfiguredThresholds() {
        runner.withPropertyValues("app.jobs.enabled=true", "app.jobs.run-on-startup=true",
                "app.jobs.contract-expiring-days=12", "app.jobs.repair-timeout-hours=24").run(context -> {
            context.getBean(StatusScheduler.class).run(new DefaultApplicationArguments());
            verify(mapper).expireContracts();
            verify(mapper).markContractsExpiring(12);
            verify(repairs).timeoutRepairOrders(24);
        });
    }
}

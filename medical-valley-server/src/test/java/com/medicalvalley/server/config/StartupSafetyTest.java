package com.medicalvalley.server.config;

import com.medicalvalley.server.ai.config.AiProperties;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.env.StandardEnvironment;
import static org.junit.jupiter.api.Assertions.*;

/** 装载真实应用配置与早期检查器，但不扫描业务组件、不装配数据源。 */
class StartupSafetyTest {
    private static final AtomicInteger BEAN_CREATIONS = new AtomicInteger();

    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties({AiProperties.class, AppJobsProperties.class})
    static class Probe {
        @Bean Object connectionBoundarySentinel() { BEAN_CREATIONS.incrementAndGet(); return new Object(); }
    }

    @BeforeEach void reset() { BEAN_CREATIONS.set(0); }

    private SpringApplication application(Map<String, Object> inputs) {
        var environment = new StandardEnvironment();
        // 不继承开发机或 CI 的凭据/功能开关，保证缺配置测试确定且无外部访问。
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().addFirst(new SystemEnvironmentPropertySource("test-inputs", inputs));
        var app = new SpringApplication(Probe.class);
        app.setEnvironment(environment);
        app.setWebApplicationType(WebApplicationType.NONE);
        app.setRegisterShutdownHook(false);
        app.setLogStartupInfo(false);
        // 这些最小启动测试不接管 JVM 全局日志，避免影响其他测试捕获超时告警。
        app.setListeners(app.getListeners().stream()
            .filter(listener -> !(listener instanceof org.springframework.boot.context.logging.LoggingApplicationListener)).toList());
        app.setDefaultProperties(Map.of("spring.main.banner-mode", "off"));
        return app;
    }

    private Map<String, Object> configured() {
        var values = new HashMap<String, Object>();
        values.put("DB_URL", "jdbc:mysql://127.0.0.1:1/medical_valley_review_config_blocked");
        values.put("DB_USERNAME", "review");
        values.put("DB_PASSWORD", "");
        return values;
    }

    private void rejected(Map<String, Object> inputs, String expectedMessage) {
        var error = assertThrows(IllegalStateException.class, () -> application(inputs).run());
        assertTrue(error.getMessage().contains(expectedMessage), error.getMessage());
        assertEquals(0, BEAN_CREATIONS.get(), "配置不完整时应在创建连接池等单例前拒绝启动");
        assertFalse(error.getMessage().contains("do-not-echo"));
    }

    @Test void missingUrlCannotFallBackToAnyDatabase() {
        var inputs = configured(); inputs.remove("DB_URL");
        rejected(inputs, "DB_URL");
    }

    @Test void blankUrlAndMissingUsernameAreRejectedBeforeBeanCreation() {
        var inputs = configured(); inputs.put("DB_URL", " "); rejected(inputs, "DB_URL");
        inputs = configured(); inputs.remove("DB_USERNAME"); rejected(inputs, "DB_USERNAME");
    }

    @Test void passwordMustBeProvidedEvenWhenAnEmptyValueIsAllowed() {
        var inputs = configured(); inputs.remove("DB_PASSWORD"); rejected(inputs, "DB_PASSWORD");
    }

    @Test void failureNeverEchoesTheConnectionStringOrPassword() {
        var inputs = configured();
        inputs.put("DB_URL", "do-not-echo-connection");
        inputs.put("DB_PASSWORD", "do-not-echo-password");
        rejected(inputs, "DB_URL");
    }

    @Test void defaultConfigurationHasNoExternalAiOrJobWrites() {
        try (var context = application(configured()).run()) {
            assertEquals(1, BEAN_CREATIONS.get());
            assertFalse(context.getBean(AiProperties.class).isEnabled());
            assertEquals(false, context.getEnvironment().getProperty("app.jobs.enabled", Boolean.class));
            assertEquals(false, context.getEnvironment().getProperty("app.jobs.run-on-startup", Boolean.class));
        }
    }

    @Test void devProfileDefaultsToMockWhenAiIsExplicitlyEnabled() {
        var inputs = configured(); inputs.put("spring.profiles.active", "dev"); inputs.put("APP_AI_ENABLED", "true");
        try (var context = application(inputs).run()) {
            assertTrue(context.getBean(AiProperties.class).isEnabled());
            assertTrue(context.getBean(AiProperties.class).isMock());
        }
    }

    @Test void directSpringPropertiesAlsoRequireNoHiddenDefaults() {
        var inputs = new HashMap<String, Object>();
        inputs.put("spring.datasource.url", "jdbc:mysql://127.0.0.1:1/medical_valley_review_direct_blocked");
        inputs.put("spring.datasource.username", "review");
        inputs.put("spring.datasource.password", "");
        try (var context = application(inputs).run()) {
            assertEquals(1, BEAN_CREATIONS.get());
            assertFalse(context.getBean(AiProperties.class).isEnabled());
        }
    }

    @Test void testProfileCannotBeSwitchedToRealAiByEnvironmentVariables() {
        var inputs = configured(); inputs.put("spring.profiles.active", "test"); inputs.put("APP_AI_ENABLED", "true");
        rejected(inputs, "test");
    }

    @Test void defaultTestProfileStillRejectsExternalAiAndJobsBeforeCreatingBeans() {
        var inputs = configured(); inputs.put("spring.profiles.default", "test");
        inputs.put("APP_AI_ENABLED", "true");
        rejected(inputs, "test");
        inputs = configured(); inputs.put("spring.profiles.default", "test");
        inputs.put("APP_JOBS_ENABLED", "true");
        rejected(inputs, "test");
    }

    @Test void defaultProductionProfileStillRejectsMockBeforeCreatingBeans() {
        var inputs = configured(); inputs.put("spring.profiles.default", "prod");
        inputs.put("APP_AI_MOCK", "true");
        rejected(inputs, "prod");
    }

    @Test void testProfileAllowsAnExplicitLocalMockWithoutJobs() {
        var inputs = configured(); inputs.put("spring.profiles.active", "test");
        inputs.put("APP_AI_ENABLED", "true"); inputs.put("APP_AI_MOCK", "true");
        try (var context = application(inputs).run()) {
            assertTrue(context.getBean(AiProperties.class).isEnabled());
            assertTrue(context.getBean(AiProperties.class).isMock());
            assertEquals(false, context.getEnvironment().getProperty("app.jobs.enabled", Boolean.class));
        }
    }

    @Test void testProfileRejectsRealAiAndScheduledWritesEvenWhenOverridden() {
        var inputs = configured(); inputs.put("spring.profiles.active", "test");
        inputs.put("app.ai.enabled", true); inputs.put("app.ai.mock", false); rejected(inputs, "test");
        inputs = configured(); inputs.put("spring.profiles.active", "test");
        inputs.put("app.jobs.enabled", true); rejected(inputs, "test");
        inputs = configured(); inputs.put("spring.profiles.active", "test");
        inputs.put("app.jobs.run-on-startup", true); rejected(inputs, "test");
    }

    @Test void productionProfileRejectsMockButAllowsExplicitOperationalSwitches() {
        var inputs = configured(); inputs.put("spring.profiles.active", "prod"); inputs.put("app.ai.mock", true);
        rejected(inputs, "prod");
        inputs.put("app.ai.mock", false); inputs.put("APP_AI_ENABLED", "true"); inputs.put("APP_JOBS_ENABLED", "true");
        try (var context = application(inputs).run()) {
            assertTrue(context.getBean(AiProperties.class).isEnabled());
            assertEquals(true, context.getEnvironment().getProperty("app.jobs.enabled", Boolean.class));
            assertEquals(false, context.getEnvironment().getProperty("app.jobs.run-on-startup", Boolean.class));
        }
    }
}

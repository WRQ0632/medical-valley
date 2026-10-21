package com.medicalvalley.server.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

/** 配置文件装载后、创建连接池和业务单例前拒绝缺失数据源及违规环境开关。
 * 仅验证配置存在与约定格式，不连接数据库，也不能证明目标已获授权或schema已迁移。
 * 安全校验通过不解除工作区禁止访问业务库的限制。
 */
public class StartupSafetyEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    @Override
    public int getOrder() { return ConfigDataEnvironmentPostProcessor.ORDER + 1; }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = required(environment, "spring.datasource.url", "DB_URL", false);
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalStateException("请显式配置有效的 MySQL JDBC 地址：DB_URL / spring.datasource.url");
        }
        required(environment, "spring.datasource.username", "DB_USERNAME", false);
        required(environment, "spring.datasource.password", "DB_PASSWORD", true);
        boolean ai = flag(environment, "app.ai.enabled");
        boolean mock = flag(environment, "app.ai.mock");
        if (environment.acceptsProfiles(Profiles.of("test")) && ((ai && !mock) || flag(environment, "app.jobs.enabled")
                || flag(environment, "app.jobs.run-on-startup"))) {
            throw new IllegalStateException("test 环境禁止真实 AI 调用和定时状态写入；请关闭 AI 或使用 mock，并关闭作业");
        }
        if (environment.acceptsProfiles(Profiles.of("prod")) && mock) {
            throw new IllegalStateException("prod 环境禁止 AI mock，请关闭 app.ai.mock");
        }
    }

    private String required(ConfigurableEnvironment environment, String property, String variable, boolean allowEmpty) {
        String value;
        try { value = environment.getProperty(property); }
        catch (IllegalArgumentException unresolved) { value = null; }
        if (value == null || value.contains("${") || (!allowEmpty && value.isBlank())) {
            // 不携带原始异常/配置值，避免连接串、账号和密码被启动日志回显。
            throw new IllegalStateException("必须显式配置 " + variable + " / " + property);
        }
        return value;
    }

    private boolean flag(ConfigurableEnvironment environment, String property) {
        try { return environment.getProperty(property, Boolean.class, false); }
        catch (IllegalArgumentException invalid) { throw new IllegalStateException(property + " 必须为布尔值"); }
    }
}

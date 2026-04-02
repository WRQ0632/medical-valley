package com.medicalvalley.server.config;

import com.medicalvalley.server.security.AuthInterceptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC配置类。
 * 配置CORS跨域资源共享和认证拦截器。
 */
@Configuration
@EnableConfigurationProperties(AppCorsProperties.class)
public class WebConfig implements WebMvcConfigurer {

    private final AppCorsProperties corsProperties;
    private final AuthInterceptor authInterceptor;

    /**
     * 构造Web配置。
     * @param corsProperties CORS配置属性
     * @param authInterceptor 认证拦截器
     */
    public WebConfig(AppCorsProperties corsProperties, AuthInterceptor authInterceptor) {
        this.corsProperties = corsProperties;
        this.authInterceptor = authInterceptor;
    }

    /**
     * 配置CORS跨域映射规则。
     * 允许/api/**路径的跨域请求，支持多种HTTP方法和自定义头信息。
     * @param registry CORS注册表
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        CorsRegistration registration = registry.addMapping("/api/**")
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);

        if (!corsProperties.getAllowedOrigins().isEmpty()) {
            registration.allowedOrigins(corsProperties.getAllowedOrigins().toArray(String[]::new));
        }

        if (!corsProperties.getAllowedOriginPatterns().isEmpty()) {
            registration.allowedOriginPatterns(corsProperties.getAllowedOriginPatterns().toArray(String[]::new));
        }
    }

    /**
     * 配置认证拦截器。
     * 拦截所有/api/**路径，排除健康检查、登录、字典查询等无需认证的接口。
     * @param registry 拦截器注册表
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
            .addPathPatterns("/api/**")
            .excludePathPatterns("/api/health", "/api/auth/login", "/api/dicts", "/api/dicts/**");
    }
}

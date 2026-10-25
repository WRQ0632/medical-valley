package com.medicalvalley.server.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.service.AuthService;
import com.medicalvalley.server.service.SettlementService;
import com.medicalvalley.server.service.SettlementAccountDisabledException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

/**
 * 认证拦截器。
 * 验证请求的Token有效性，将用户信息存入UserContext。
 * 区分入驻平台(/api/settlement/)和园区管理平台(/api/**)两种认证方式。
 * 认证前、异步转交和请求完成时清理线程身份；权限及企业归属仍由切面/业务服务检查。
 */
@Component
public class AuthInterceptor implements AsyncHandlerInterceptor {

    private final AuthService authService;
    private final SettlementService settlementService;
    private final ObjectMapper objectMapper;

    /**
     * 构造认证拦截器。
     * @param authService 园区管理认证服务
     * @param settlementService 入驻平台认证服务
     * @param objectMapper JSON对象映射器
     */
    public AuthInterceptor(AuthService authService, SettlementService settlementService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.settlementService = settlementService;
        this.objectMapper = objectMapper;
    }

    /**
     * 请求预处理，验证用户身份。
     * @param request HTTP请求
     * @param response HTTP响应
     * @param handler 处理器
     * @return 认证成功返回true，否则返回false
     * @throws Exception 处理过程中的异常
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        UserContext.clear();
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            response.setStatus(HttpServletResponse.SC_OK);
            return true;
        }

        String path = request.getRequestURI();
        String authorization = request.getHeader("Authorization");
        String token = authorization == null ? "" : authorization.replace("Bearer ", "").trim();

        // settlement 接口使用自己的验证逻辑
        if (path.startsWith("/api/settlement/")) {
            try {
                if ("POST".equals(request.getMethod()) && (path.equals("/api/settlement/auth/login") || path.equals("/api/settlement/auth/register"))) {
                    return true;
                }
                var user = settlementService.getCurrentUser(token);
                if (user.passwordChangeRequired() && !passwordOnly(request, true)) return rejectPassword(response);
                UserContext.setCurrentUser(user);
                return true;
            } catch (SecurityException exception) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ApiResponse<Void> failure = exception instanceof SettlementAccountDisabledException
                    ? ApiResponse.failure(SettlementAccountDisabledException.CODE, exception.getMessage())
                    : ApiResponse.failure(exception.getMessage());
                objectMapper.writeValue(response.getWriter(), failure);
                return false;
            } catch (IllegalArgumentException exception) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                objectMapper.writeValue(response.getWriter(), ApiResponse.failure(exception.getMessage()));
                return false;
            }
        }

        // park 接口验证
        try {
            AuthUser user = authService.requireCurrentUser(token);
            if (user.passwordChangeRequired() && !passwordOnly(request, false)) return rejectPassword(response);
            UserContext.setCurrentUser(user);
            return true;
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            objectMapper.writeValue(response.getWriter(), ApiResponse.failure(exception.getMessage()));
            return false;
        }
    }

    private boolean passwordOnly(HttpServletRequest request, boolean settlement) {
        String prefix = settlement ? "/api/settlement/auth" : "/api/auth";
        String path = request.getRequestURI();
        return ("GET".equals(request.getMethod()) && path.equals(prefix + "/me"))
            || ("POST".equals(request.getMethod()) && path.equals(prefix + "/logout"))
            || ("PUT".equals(request.getMethod()) && path.equals(settlement
                ? "/api/settlement/profile/password" : "/api/auth/password"));
    }

    private boolean rejectPassword(HttpServletResponse response) throws java.io.IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), ApiResponse.failure("PASSWORD_CHANGE_REQUIRED", "请先修改登录密码"));
        return false;
    }

    /**
     * 请求完成后清理用户上下文。
     * @param request HTTP请求
     * @param response HTTP响应
     * @param handler 处理器
     * @param ex 异常信息
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    /** SSE 转入异步处理时原请求线程即被释放，必须在此清理其身份。 */
    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
    }
}

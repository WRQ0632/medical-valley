package com.medicalvalley.server.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.service.AuthService;
import com.medicalvalley.server.service.SettlementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthService authService;
    private final SettlementService settlementService;
    private final ObjectMapper objectMapper;

    public AuthInterceptor(AuthService authService, SettlementService settlementService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.settlementService = settlementService;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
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
                if (path.startsWith("/api/settlement/auth/")) {
                    return true;
                }
                var user = settlementService.getCurrentUser(token);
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

        // park 接口验证
        try {
            AuthUser user = authService.requireCurrentUser(token);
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

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}

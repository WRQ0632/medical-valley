package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.auth.LoginRequest;
import com.medicalvalley.server.modules.auth.LoginResponse;
import com.medicalvalley.server.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证控制器
 * 处理系统用户的登录、登出、获取当前用户信息等认证相关操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 用户登录
     * 验证用户凭据并返回登录凭证
     *
     * @param request 登录请求参数，包含用户名和密码
     * @return ApiResponse 包含登录结果及认证令牌
     */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("登录成功", authService.login(request));
    }

    /**
     * 获取当前登录用户信息
     * 根据token解析并返回当前登录用户详情
     *
     * @param authorization 用户授权令牌，格式为"Bearer {token}"，可选
     * @return ApiResponse 包含当前用户信息
     */
    @GetMapping("/me")
    public ApiResponse<AuthUser> me(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = authorization == null ? "" : authorization.replace("Bearer ", "");
        return ApiResponse.success(authService.getCurrentUser(token));
    }

    @org.springframework.web.bind.annotation.PutMapping("/password")
    public ApiResponse<Void> changePassword(
        @RequestHeader("Authorization") String authorization,
        @Valid @RequestBody com.medicalvalley.server.modules.settlement.SettlementPasswordUpdateRequest request
    ) {
        authService.changePassword(authorization.replace("Bearer ", "").trim(), request);
        return ApiResponse.success("密码已修改，请重新登录", null);
    }

    /**
     * 用户登出
     * 清除用户当前会话，使其token失效
     *
     * @param authorization 用户授权令牌，格式为"Bearer {token}"，可选
     * @return ApiResponse 包含操作结果
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = authorization == null ? "" : authorization.replace("Bearer ", "");
        authService.logout(token);
        return ApiResponse.success("退出成功", null);
    }
}

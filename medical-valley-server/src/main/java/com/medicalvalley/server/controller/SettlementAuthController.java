package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 结算平台认证控制器
 * 处理结算平台用户的注册、登录、登出等认证相关操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/auth")
public class SettlementAuthController {

    private final SettlementService settlementService;

    public SettlementAuthController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 结算平台用户注册
     * 创建新的结算平台用户账号
     *
     * @param request 注册请求参数，包含用户名、密码等必填信息
     * @return ApiResponse 包含注册结果及登录响应信息
     */
    @PostMapping("/register")
    public ApiResponse<SettlementLoginResponse> register(@Valid @RequestBody SettlementRegisterRequest request) {
        var result = settlementService.register(request);
        return ApiResponse.success(result);
    }

    /**
     * 结算平台用户登录
     * 验证用户凭据并返回登录凭证
     *
     * @param request 登录请求参数，包含用户名和密码
     * @return ApiResponse 包含登录结果及认证令牌
     */
    @PostMapping("/login")
    public ApiResponse<SettlementLoginResponse> login(@Valid @RequestBody SettlementLoginRequest request) {
        var result = settlementService.login(request);
        return ApiResponse.success(result);
    }

    /**
     * 结算平台用户登出
     * 清除用户当前会话，使其token失效
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @return ApiResponse 包含操作结果
     */
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        settlementService.logout(actualToken);
        return ApiResponse.success(null);
    }

    /**
     * 获取当前登录用户信息
     * 根据token解析并返回当前登录用户详情
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @return ApiResponse 包含当前用户信息
     */
    @GetMapping("/me")
    public ApiResponse<SettlementAuthUser> getCurrentUser(@RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var user = settlementService.getCurrentUser(actualToken);
        return ApiResponse.success(user);
    }
}

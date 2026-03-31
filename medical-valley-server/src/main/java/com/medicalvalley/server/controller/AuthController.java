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

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("登录成功", authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<AuthUser> me(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = authorization == null ? "" : authorization.replace("Bearer ", "");
        return ApiResponse.success(authService.getCurrentUser(token));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(
        @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        String token = authorization == null ? "" : authorization.replace("Bearer ", "");
        authService.logout(token);
        return ApiResponse.success("退出成功", null);
    }
}

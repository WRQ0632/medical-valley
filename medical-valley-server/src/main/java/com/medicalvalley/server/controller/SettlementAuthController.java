package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settlement/auth")
public class SettlementAuthController {

    private final SettlementService settlementService;

    public SettlementAuthController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/register")
    public ApiResponse<SettlementLoginResponse> register(@Valid @RequestBody SettlementRegisterRequest request) {
        var result = settlementService.register(request);
        return ApiResponse.success(result);
    }

    @PostMapping("/login")
    public ApiResponse<SettlementLoginResponse> login(@Valid @RequestBody SettlementLoginRequest request) {
        var result = settlementService.login(request);
        return ApiResponse.success(result);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        settlementService.logout(actualToken);
        return ApiResponse.success(null);
    }

    @GetMapping("/me")
    public ApiResponse<SettlementAuthUser> getCurrentUser(@RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var user = settlementService.getCurrentUser(actualToken);
        return ApiResponse.success(user);
    }
}

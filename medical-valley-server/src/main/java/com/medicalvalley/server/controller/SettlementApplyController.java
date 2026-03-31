package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settlement/apply")
public class SettlementApplyController {

    private final SettlementService settlementService;

    public SettlementApplyController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping("/list")
    public ApiResponse<PageResponse<SettlementApplyItem>> list(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listApplies(actualToken);
        return ApiResponse.success(result);
    }

    @PostMapping("/submit")
    public ApiResponse<SettlementLoginResponse> submitApply(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementApplyRequest request) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.submitApply(actualToken, request);
        return ApiResponse.success(result);
    }
}

package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.SettlementRepairItem;
import com.medicalvalley.server.modules.settlement.SettlementRepairRequest;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settlement/repairs")
public class SettlementRepairController {

    private final SettlementService settlementService;

    public SettlementRepairController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping("/list")
    public ApiResponse<List<SettlementRepairItem>> list(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listRepairs(actualToken);
        return ApiResponse.success(result);
    }

    @PostMapping("/submit")
    public ApiResponse<SettlementRepairItem> submit(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementRepairRequest request) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.submitRepair(actualToken, request);
        return ApiResponse.success("提交成功", result);
    }
}

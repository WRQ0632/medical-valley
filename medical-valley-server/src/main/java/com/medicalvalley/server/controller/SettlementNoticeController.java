package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.SettlementNoticeItem;
import com.medicalvalley.server.service.SettlementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settlement/notices")
public class SettlementNoticeController {

    private final SettlementService settlementService;

    public SettlementNoticeController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping("/list")
    public ApiResponse<List<SettlementNoticeItem>> list(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listNotices(actualToken);
        return ApiResponse.success(result);
    }
}

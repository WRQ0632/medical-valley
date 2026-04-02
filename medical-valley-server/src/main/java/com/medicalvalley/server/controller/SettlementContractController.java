package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.SettlementContractItem;
import com.medicalvalley.server.service.SettlementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 结算平台合同控制器
 * 处理结算平台合同相关业务，提供合同列表查询功能
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/contracts")
public class SettlementContractController {

    private final SettlementService settlementService;

    public SettlementContractController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取合同列表
     * 查询当前用户所属企业的所有合同记录
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @return ApiResponse 包含合同项列表
     */
    @GetMapping("/list")
    public ApiResponse<List<SettlementContractItem>> list(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listContracts(actualToken);
        return ApiResponse.success(result);
    }
}

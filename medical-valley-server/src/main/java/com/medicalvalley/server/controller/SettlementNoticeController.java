package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.modules.settlement.SettlementNoticeItem;
import com.medicalvalley.server.service.SettlementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 结算平台通知控制器
 * 处理结算平台通知公告相关业务，提供通知列表查询功能
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/notices")
public class SettlementNoticeController {

    private final SettlementService settlementService;

    public SettlementNoticeController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取通知列表
     * 查询当前用户可查看的所有结算平台通知公告
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @return ApiResponse 包含通知项列表
     */
    @GetMapping("/list")
    public ApiResponse<List<SettlementNoticeItem>> list(
            @RequestHeader("Authorization") String token) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listNotices(actualToken);
        return ApiResponse.success(result);
    }
}

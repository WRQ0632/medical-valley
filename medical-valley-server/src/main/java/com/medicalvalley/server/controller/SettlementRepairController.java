package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.settlement.SettlementRepairItem;
import com.medicalvalley.server.modules.settlement.SettlementRepairRequest;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 结算平台报修控制器
 * 处理结算平台报修相关业务，包括报修列表查询和提交新报修
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/repairs")
public class SettlementRepairController {

    private final SettlementService settlementService;

    public SettlementRepairController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取报修列表
     * 分页查询当前用户所属企业的报修记录
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条
     * @return ApiResponse 包含报修分页列表数据
     */
    @GetMapping("/list")
    public ApiResponse<PageResponse<SettlementRepairItem>> list(
            @RequestHeader("Authorization") String token,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "500") int pageSize) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listRepairs(actualToken, page, pageSize);
        return ApiResponse.success(result);
    }

    @GetMapping("/{id}/history")
    public ApiResponse<com.medicalvalley.server.modules.repair.RepairHistory> history(
            @RequestHeader("Authorization") String token, @org.springframework.web.bind.annotation.PathVariable long id) {
        return ApiResponse.success(settlementService.getRepairHistory(token.replace("Bearer ", ""),id));
    }

    /**
     * 提交报修
     * 创建新的报修工单
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param request 报修请求参数，包含报修类型、描述、联系方式等信息
     * @return ApiResponse 包含提交结果及报修详情
     */
    @PostMapping("/submit")
    public ApiResponse<SettlementRepairItem> submit(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementRepairRequest request) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.submitRepair(actualToken, request);
        return ApiResponse.success("提交成功", result);
    }
}

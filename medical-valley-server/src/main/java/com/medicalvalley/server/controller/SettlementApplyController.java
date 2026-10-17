package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.service.SettlementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 结算平台申请控制器
 * 处理结算平台入驻申请相关业务，包括申请列表查询和提交新申请
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/apply")
public class SettlementApplyController {

    private final SettlementService settlementService;

    public SettlementApplyController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取申请列表
     * 分页查询当前用户的结算平台申请记录
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条
     * @return ApiResponse 包含申请列表分页数据
     */
    @GetMapping("/list")
    public ApiResponse<PageResponse<SettlementApplyItem>> list(
            @RequestHeader("Authorization") String token,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "500") int pageSize) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listApplies(actualToken, page, pageSize);
        return ApiResponse.success(result);
    }

    /**
     * 提交结算申请
     * 创建新的结算平台入驻申请
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param request 申请请求参数，包含申请相关详细信息
     * @return ApiResponse 包含申请ID与申请编号
     */
    @PostMapping("/submit")
    public ApiResponse<SettlementApplySubmitResponse> submitApply(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementApplyRequest request) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.submitApply(actualToken, request);
        return ApiResponse.success(result);
    }
}

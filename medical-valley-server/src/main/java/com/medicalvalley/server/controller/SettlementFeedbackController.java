package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.settlement.SettlementFeedbackItem;
import com.medicalvalley.server.modules.settlement.SettlementFeedbackRequest;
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
 * 入驻平台意见反馈控制器
 * 处理入驻企业意见反馈相关业务，包括反馈列表查询和提交新反馈
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/settlement/feedbacks")
public class SettlementFeedbackController {

    private final SettlementService settlementService;

    public SettlementFeedbackController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /**
     * 获取意见反馈列表
     * 分页查询当前用户所属企业的反馈记录
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条
     * @return ApiResponse 包含反馈分页列表数据
     */
    @GetMapping("/list")
    public ApiResponse<PageResponse<SettlementFeedbackItem>> list(
            @RequestHeader("Authorization") String token,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "500") int pageSize) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.listFeedbacks(actualToken, page, pageSize);
        return ApiResponse.success(result);
    }

    /**
     * 提交意见反馈
     * 创建新的反馈记录
     *
     * @param token 用户授权令牌，格式为"Bearer {token}"
     * @param request 反馈请求参数，包含反馈类型、内容等信息
     * @return ApiResponse 包含提交结果及反馈详情
     */
    @PostMapping("/submit")
    public ApiResponse<SettlementFeedbackItem> submit(
            @RequestHeader("Authorization") String token,
            @Valid @RequestBody SettlementFeedbackRequest request) {
        String actualToken = token.replace("Bearer ", "");
        var result = settlementService.submitFeedback(actualToken, request);
        return ApiResponse.success("提交成功", result);
    }
}

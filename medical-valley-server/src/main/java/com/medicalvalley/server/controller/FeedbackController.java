package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
import com.medicalvalley.server.modules.feedback.FeedbackProcessTimeStatsResponse;
import com.medicalvalley.server.modules.feedback.FeedbackUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.FeedbackService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 反馈控制器
 * 处理用户反馈信息管理相关业务，包括反馈的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/feedbacks")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    /**
     * 获取反馈列表
     * 分页查询反馈信息，支持按关键字、状态、类型筛选
     *
     * @param keyword 搜索关键字，用于匹配反馈内容或相关描述，可选
     * @param status 反馈状态筛选条件，可选（如：待处理、处理中、已处理）
     * @param type 反馈类型筛选条件，可选（如：建议、投诉、咨询）
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含反馈分页列表数据
     */
    @GetMapping
    @RequirePermission("feedback:view")
    public ApiResponse<PageResponse<FeedbackItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(feedbackService.listFeedbacks(keyword, status, type, page, pageSize));
    }

    /**
     * 获取反馈处理时效统计
     * 返回全部反馈的平均处理时长及按类型分组的平均处理时长（单位：小时）
     *
     * @return ApiResponse 包含反馈处理时效统计数据
     */
    @GetMapping("/stats/process-time")
    @RequirePermission("feedback:view")
    public ApiResponse<FeedbackProcessTimeStatsResponse> processTimeStats() {
        return ApiResponse.success(feedbackService.getProcessTimeStats());
    }

    /**
     * 获取反馈详情
     * 根据反馈ID查询反馈的详细信息
     *
     * @param id 反馈唯一标识
     * @return ApiResponse 包含反馈详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("feedback:view")
    public ApiResponse<FeedbackItem> detail(@PathVariable String id) {
        return ApiResponse.success(feedbackService.getFeedback(id));
    }

    /**
     * 创建反馈
     * 提交新的用户反馈
     *
     * @param request 反馈创建请求参数，包含反馈类型、内容、联系方式等必填信息
     * @return ApiResponse 包含创建成功的反馈信息
     */
    @PostMapping
    @RequirePermission("feedback:create")
    public ApiResponse<FeedbackItem> create(@Valid @RequestBody FeedbackUpsertRequest request) {
        return ApiResponse.success("反馈创建成功", feedbackService.createFeedback(request));
    }

    /**
     * 更新反馈信息
     * 修改指定反馈的状态或处理结果
     *
     * @param id 反馈唯一标识
     * @param request 反馈更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的反馈信息
     */
    @PutMapping("/{id}")
    @RequirePermission("feedback:update,feedback:reply")
    public ApiResponse<FeedbackItem> update(@PathVariable String id, @Valid @RequestBody FeedbackUpsertRequest request) {
        return ApiResponse.success("反馈更新成功", feedbackService.updateFeedback(id, request));
    }

    /**
     * 删除反馈
     * 从系统中移除指定的反馈记录
     *
     * @param id 反馈唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("feedback:delete")
    public ApiResponse<Void> delete(@PathVariable String id) {
        feedbackService.deleteFeedback(id);
        return ApiResponse.success("反馈删除成功", null);
    }
}

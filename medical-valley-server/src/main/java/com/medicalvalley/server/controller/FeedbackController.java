package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.feedback.FeedbackItem;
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

@RestController
@RequestMapping("/api/feedbacks")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @GetMapping
    @RequirePermission("feedback:view")
    public ApiResponse<PageResponse<FeedbackItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type
    ) {
        return ApiResponse.success(feedbackService.listFeedbacks(keyword, status, type));
    }

    @GetMapping("/{id}")
    @RequirePermission("feedback:view")
    public ApiResponse<FeedbackItem> detail(@PathVariable String id) {
        return ApiResponse.success(feedbackService.getFeedback(id));
    }

    @PostMapping
    @RequirePermission("feedback:create")
    public ApiResponse<FeedbackItem> create(@Valid @RequestBody FeedbackUpsertRequest request) {
        return ApiResponse.success("反馈创建成功", feedbackService.createFeedback(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("feedback:update")
    public ApiResponse<FeedbackItem> update(@PathVariable String id, @Valid @RequestBody FeedbackUpsertRequest request) {
        return ApiResponse.success("反馈更新成功", feedbackService.updateFeedback(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("feedback:delete")
    public ApiResponse<Void> delete(@PathVariable String id) {
        feedbackService.deleteFeedback(id);
        return ApiResponse.success("反馈删除成功", null);
    }
}

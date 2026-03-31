package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.ApplyService;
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
@RequestMapping("/api/applies")
public class ApplyController {

    private final ApplyService applyService;

    public ApplyController(ApplyService applyService) {
        this.applyService = applyService;
    }

    @GetMapping
    @RequirePermission("apply:view")
    public ApiResponse<PageResponse<ApplyItem>> list(@RequestParam(required = false) String status) {
        return ApiResponse.success(applyService.listApplies(status));
    }

    @GetMapping("/{id}")
    @RequirePermission("apply:view")
    public ApiResponse<ApplyItem> detail(@PathVariable long id) {
        return ApiResponse.success(applyService.getApply(id));
    }

    @PostMapping
    @RequirePermission("apply:create")
    public ApiResponse<ApplyItem> create(@Valid @RequestBody ApplyUpsertRequest request) {
        return ApiResponse.success("创建成功", applyService.createApply(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("apply:update")
    public ApiResponse<ApplyItem> update(@PathVariable long id, @Valid @RequestBody ApplyUpsertRequest request) {
        return ApiResponse.success("更新成功", applyService.updateApply(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("apply:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        applyService.deleteApply(id);
        return ApiResponse.success("删除成功", null);
    }
}

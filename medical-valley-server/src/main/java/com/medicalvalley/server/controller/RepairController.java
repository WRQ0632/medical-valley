package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.RepairService;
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
@RequestMapping("/api/repairs")
public class RepairController {

    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    @GetMapping
    @RequirePermission("repair:view")
    public ApiResponse<PageResponse<RepairItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type
    ) {
        return ApiResponse.success(repairService.listRepairs(keyword, status, type));
    }

    @GetMapping("/{id}")
    @RequirePermission("repair:view")
    public ApiResponse<RepairItem> detail(@PathVariable long id) {
        return ApiResponse.success(repairService.getRepair(id));
    }

    @PostMapping
    @RequirePermission("repair:create")
    public ApiResponse<RepairItem> create(@Valid @RequestBody RepairUpsertRequest request) {
        return ApiResponse.success("创建成功", repairService.createRepair(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("repair:update")
    public ApiResponse<RepairItem> update(@PathVariable long id, @Valid @RequestBody RepairUpsertRequest request) {
        return ApiResponse.success("更新成功", repairService.updateRepair(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("repair:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        repairService.deleteRepair(id);
        return ApiResponse.success("删除成功", null);
    }
}

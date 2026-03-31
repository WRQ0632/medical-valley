package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseItem;
import com.medicalvalley.server.modules.enterprise.EnterpriseUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.EnterpriseService;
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
@RequestMapping("/api/enterprises")
public class EnterpriseController {

    private final EnterpriseService enterpriseService;

    public EnterpriseController(EnterpriseService enterpriseService) {
        this.enterpriseService = enterpriseService;
    }

    @GetMapping
    @RequirePermission("enterprise:view")
    public ApiResponse<PageResponse<EnterpriseItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ApiResponse.success(enterpriseService.listEnterprises(keyword, status, page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("enterprise:view")
    public ApiResponse<EnterpriseItem> detail(@PathVariable long id) {
        return ApiResponse.success(enterpriseService.getEnterprise(id));
    }

    @PostMapping
    @RequirePermission("enterprise:create")
    public ApiResponse<EnterpriseItem> create(@Valid @RequestBody EnterpriseUpsertRequest request) {
        return ApiResponse.success("创建成功", enterpriseService.createEnterprise(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("enterprise:update")
    public ApiResponse<EnterpriseItem> update(@PathVariable long id, @Valid @RequestBody EnterpriseUpsertRequest request) {
        return ApiResponse.success("更新成功", enterpriseService.updateEnterprise(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("enterprise:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        enterpriseService.deleteEnterprise(id);
        return ApiResponse.success("删除成功", null);
    }
}

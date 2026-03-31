package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.admin.AdminItem;
import com.medicalvalley.server.modules.admin.AdminUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.AdminService;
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
@RequestMapping("/api/admins")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @RequirePermission("admin:view")
    public ApiResponse<PageResponse<AdminItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String role,
        @RequestParam(required = false) String department
    ) {
        return ApiResponse.success(adminService.listAdmins(keyword, role, department));
    }

    @GetMapping("/{id}")
    @RequirePermission("admin:view")
    public ApiResponse<AdminItem> detail(@PathVariable long id) {
        return ApiResponse.success(adminService.getAdmin(id));
    }

    @PostMapping
    @RequirePermission("admin:create")
    public ApiResponse<AdminItem> create(@Valid @RequestBody AdminUpsertRequest request) {
        return ApiResponse.success("管理员创建成功", adminService.createAdmin(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("admin:update")
    public ApiResponse<AdminItem> update(@PathVariable long id, @Valid @RequestBody AdminUpsertRequest request) {
        return ApiResponse.success("管理员更新成功", adminService.updateAdmin(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("admin:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        adminService.deleteAdmin(id);
        return ApiResponse.success("管理员删除成功", null);
    }
}

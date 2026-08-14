package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.admin.AdminDistributionResponse;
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

/**
 * 管理员控制器
 * 处理系统管理员信息管理相关业务，包括管理员的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/admins")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /**
     * 获取管理员列表
     * 分页查询管理员信息，支持按关键字、角色、部门筛选
     *
     * @param keyword 搜索关键字，用于匹配管理员姓名或用户名，可选
     * @param role 角色筛选条件，可选（如：超级管理员、普通管理员）
     * @param department 部门筛选条件，可选
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含管理员分页列表数据
     */
    @GetMapping
    @RequirePermission("admin:view")
    public ApiResponse<PageResponse<AdminItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String role,
        @RequestParam(required = false) String department,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(adminService.listAdmins(keyword, role, department, page, pageSize));
    }

    /**
     * 获取管理员分布统计
     * 返回角色分布、部门人员分布（全量聚合，供图表使用，不受列表分页影响）
     *
     * @return ApiResponse 包含管理员分布统计数据
     */
    @GetMapping("/stats/distribution")
    @RequirePermission("admin:view")
    public ApiResponse<AdminDistributionResponse> distribution() {
        return ApiResponse.success(adminService.getDistribution());
    }

    /**
     * 获取管理员详情
     * 根据管理员ID查询管理员的详细信息
     *
     * @param id 管理员唯一标识
     * @return ApiResponse 包含管理员详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("admin:view")
    public ApiResponse<AdminItem> detail(@PathVariable long id) {
        return ApiResponse.success(adminService.getAdmin(id));
    }

    /**
     * 创建管理员
     * 添加新的管理员账号到系统
     *
     * @param request 管理员创建请求参数，包含用户名、密码、姓名、角色、部门等必填信息
     * @return ApiResponse 包含创建成功的管理员信息
     */
    @PostMapping
    @RequirePermission("admin:create")
    public ApiResponse<AdminItem> create(@Valid @RequestBody AdminUpsertRequest request) {
        return ApiResponse.success("管理员创建成功", adminService.createAdmin(request));
    }

    /**
     * 更新管理员信息
     * 修改指定管理员的信息或角色权限
     *
     * @param id 管理员唯一标识
     * @param request 管理员更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的管理员信息
     */
    @PutMapping("/{id}")
    @RequirePermission("admin:update")
    public ApiResponse<AdminItem> update(@PathVariable long id, @Valid @RequestBody AdminUpsertRequest request) {
        return ApiResponse.success("管理员更新成功", adminService.updateAdmin(id, request));
    }

    /**
     * 删除管理员
     * 从系统中移除指定的管理员账号
     *
     * @param id 管理员唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("admin:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        adminService.deleteAdmin(id);
        return ApiResponse.success("管理员删除成功", null);
    }
}

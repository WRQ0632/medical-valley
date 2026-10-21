package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.repair.RepairItem;
import com.medicalvalley.server.modules.repair.RepairStatsResponse;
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

/**
 * 报修控制器
 * 处理设施报修信息管理相关业务，包括报修单的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/repairs")
public class RepairController {

    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    /**
     * 获取报修列表
     * 分页查询报修信息，支持按关键字、状态、类型筛选
     *
     * @param keyword 搜索关键字，用于匹配报修内容或相关位置，可选
     * @param status 报修状态筛选条件，可选（如：待处理、处理中、已完成）
     * @param type 报修类型筛选条件，可选（如：水电维修、设施损坏）
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，未传时服务端默认500条
     * @return ApiResponse 包含报修分页列表数据
     */
    @GetMapping
    @RequirePermission("repair:view")
    public ApiResponse<PageResponse<RepairItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(repairService.listRepairs(keyword, status, type, page, pageSize));
    }

    /**
     * 获取报修工单统计
     * 返回各状态工单数量、处理中平均进度和完成率
     * 同时返回有效时间样本的实际响应/完成时效。
     *
     * @return ApiResponse 包含报修工单统计数据
     */
    @GetMapping("/stats")
    @RequirePermission("repair:view")
    public ApiResponse<RepairStatsResponse> stats() {
        return ApiResponse.success(repairService.getRepairStats());
    }

    /**
     * 获取报修详情
     * 根据报修ID查询报修的详细信息
     *
     * @param id 报修唯一标识
     * @return ApiResponse 包含报修详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("repair:view")
    public ApiResponse<RepairItem> detail(@PathVariable long id) {
        return ApiResponse.success(repairService.getRepair(id));
    }

    @GetMapping("/{id}/history")
    @RequirePermission("repair:view")
    public ApiResponse<com.medicalvalley.server.modules.repair.RepairHistory> history(@PathVariable long id) {
        return ApiResponse.success(repairService.getRepairHistory(id));
    }

    /**
     * 创建报修
     * 提交新的报修工单
     *
     * @param request 报修创建请求参数，包含报修类型、描述、位置、联系方式等必填信息
     * @return ApiResponse 包含创建成功的报修信息
     */
    @PostMapping
    @RequirePermission("repair:create")
    public ApiResponse<RepairItem> create(@Valid @RequestBody RepairUpsertRequest request) {
        return ApiResponse.success("创建成功", repairService.createManagedRepair(request));
    }

    /**
     * 更新报修信息
     * 修改指定报修工单的信息或状态
     *
     * @param id 报修唯一标识
     * @param request 报修更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的报修信息
     */
    @PutMapping("/{id}")
    @RequirePermission("repair:update,repair:process")
    public ApiResponse<RepairItem> update(@PathVariable long id, @Valid @RequestBody RepairUpsertRequest request) {
        return ApiResponse.success("更新成功", repairService.updateRepair(id, request));
    }

    /**
     * 删除报修
     * 从系统中移除指定的报修记录
     *
     * @param id 报修唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("repair:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        repairService.deleteRepair(id);
        return ApiResponse.success("删除成功", null);
    }
}

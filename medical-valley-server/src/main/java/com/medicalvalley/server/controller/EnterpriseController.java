package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.enterprise.EnterpriseDistributionResponse;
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

/**
 * 企业控制器
 * 处理企业信息管理相关业务，包括企业的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/enterprises")
public class EnterpriseController {

    private final EnterpriseService enterpriseService;

    public EnterpriseController(EnterpriseService enterpriseService) {
        this.enterpriseService = enterpriseService;
    }

    /**
     * 获取企业列表
     * 分页查询企业信息，支持按关键字、状态筛选
     *
     * @param keyword 搜索关键字，用于匹配企业名称或其他字段，可选
     * @param status 企业状态筛选条件，可选
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认10条
     * @return ApiResponse 包含企业分页列表数据
     */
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

    /**
     * 获取企业分布统计
     * 返回行业分布、规模分布（全量聚合，供企业页图表使用，不受列表分页影响）
     *
     * @return ApiResponse 包含企业分布统计数据
     */
    @GetMapping("/stats/distribution")
    @RequirePermission("enterprise:view")
    public ApiResponse<EnterpriseDistributionResponse> distribution() {
        return ApiResponse.success(enterpriseService.getDistribution());
    }

    /**
     * 获取企业详情
     * 根据企业ID查询企业的详细信息
     *
     * @param id 企业唯一标识
     * @return ApiResponse 包含企业详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("enterprise:view")
    public ApiResponse<EnterpriseItem> detail(@PathVariable long id) {
        return ApiResponse.success(enterpriseService.getEnterprise(id));
    }

    /**
     * 创建企业
     * 添加新的企业信息到系统
     *
     * @param request 企业创建请求参数，包含企业名称、联系人、联系方式等必填信息
     * @return ApiResponse 包含创建成功的企业信息
     */
    @PostMapping
    @RequirePermission("enterprise:create")
    public ApiResponse<EnterpriseItem> create(@Valid @RequestBody EnterpriseUpsertRequest request) {
        return ApiResponse.success("创建成功", enterpriseService.createEnterprise(request));
    }

    /**
     * 更新企业信息
     * 修改指定企业的信息
     *
     * @param id 企业唯一标识
     * @param request 企业更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的企业信息
     */
    @PutMapping("/{id}")
    @RequirePermission("enterprise:update")
    public ApiResponse<EnterpriseItem> update(@PathVariable long id, @Valid @RequestBody EnterpriseUpsertRequest request) {
        return ApiResponse.success("更新成功", enterpriseService.updateEnterprise(id, request));
    }

    /**
     * 删除企业
     * 从系统中移除指定的企业记录
     *
     * @param id 企业唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("enterprise:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        enterpriseService.deleteEnterprise(id);
        return ApiResponse.success("删除成功", null);
    }
}

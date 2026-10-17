package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.contract.ContractAmountTrendResponse;
import com.medicalvalley.server.modules.contract.ContractItem;
import com.medicalvalley.server.modules.contract.ContractUpsertRequest;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.ContractService;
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
 * 合同控制器
 * 处理合同信息管理相关业务，包括合同的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    /**
     * 获取合同列表
     * 分页查询合同信息，支持按关键字、状态、类型筛选
     *
     * @param keyword 搜索关键字，用于匹配合同名称或相关企业名称，可选
     * @param status 合同状态筛选条件，可选（如：生效中、已到期、已终止）
     * @param type 合同类型筛选条件，可选（如：租赁合同、服务合同）
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含合同分页列表数据
     */
    @GetMapping
    @RequirePermission("contract:view")
    public ApiResponse<PageResponse<ContractItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(contractService.listContracts(keyword, status, type, page, pageSize));
    }

    /**
     * 获取合同金额月度趋势
     * 返回近12个月按签订月份分组的合同金额合计，无数据月份补零
     *
     * @return ApiResponse 包含合同金额月度趋势数据
     */
    @GetMapping("/amount-trend")
    @RequirePermission("contract:view")
    public ApiResponse<ContractAmountTrendResponse> amountTrend() {
        return ApiResponse.success(contractService.getAmountTrend());
    }

    /** 查询指定天数内到期的合同。
     * @param days 到期窗口天数，范围为 1 至 365
     * @param limit 最多返回条数
     * @return 即将到期的合同分页结果
     */
    @GetMapping("/expiring")
    @RequirePermission("contract:view")
    public ApiResponse<PageResponse<ContractItem>> expiring(@RequestParam(defaultValue = "3") int days,
            @RequestParam(defaultValue = "10") int limit) {
        if (days < 1 || days > 365) throw new IllegalArgumentException("天数必须在 1～365 之间");
        return ApiResponse.success(contractService.listExpiringContracts(days, limit));
    }

    /**
     * 获取合同详情
     * 根据合同ID查询合同的详细信息
     *
     * @param id 合同唯一标识
     * @return ApiResponse 包含合同详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("contract:view")
    public ApiResponse<ContractItem> detail(@PathVariable long id) {
        return ApiResponse.success(contractService.getContract(id));
    }

    /**
     * 创建合同
     * 添加新的合同信息到系统
     *
     * @param request 合同创建请求参数，包含合同名称、甲方乙方、金额、期限等必填信息
     * @return ApiResponse 包含创建成功的合同信息
     */
    @PostMapping
    @RequirePermission("contract:create")
    public ApiResponse<ContractItem> create(@Valid @RequestBody ContractUpsertRequest request) {
        return ApiResponse.success("创建成功", contractService.createContract(request));
    }

    /**
     * 更新合同信息
     * 修改指定合同的信息
     *
     * @param id 合同唯一标识
     * @param request 合同更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的合同信息
     */
    @PutMapping("/{id}")
    @RequirePermission("contract:update")
    public ApiResponse<ContractItem> update(@PathVariable long id, @Valid @RequestBody ContractUpsertRequest request) {
        return ApiResponse.success("更新成功", contractService.updateContract(id, request));
    }

    /**
     * 删除合同
     * 从系统中移除指定的合同记录
     *
     * @param id 合同唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("contract:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        contractService.deleteContract(id);
        return ApiResponse.success("删除成功", null);
    }
}

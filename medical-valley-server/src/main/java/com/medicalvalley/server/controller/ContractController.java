package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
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

@RestController
@RequestMapping("/api/contracts")
public class ContractController {

    private final ContractService contractService;

    public ContractController(ContractService contractService) {
        this.contractService = contractService;
    }

    @GetMapping
    @RequirePermission("contract:view")
    public ApiResponse<PageResponse<ContractItem>> list(
        @RequestParam(required = false) String keyword,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String type
    ) {
        return ApiResponse.success(contractService.listContracts(keyword, status, type));
    }

    @GetMapping("/{id}")
    @RequirePermission("contract:view")
    public ApiResponse<ContractItem> detail(@PathVariable long id) {
        return ApiResponse.success(contractService.getContract(id));
    }

    @PostMapping
    @RequirePermission("contract:create")
    public ApiResponse<ContractItem> create(@Valid @RequestBody ContractUpsertRequest request) {
        return ApiResponse.success("创建成功", contractService.createContract(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("contract:update")
    public ApiResponse<ContractItem> update(@PathVariable long id, @Valid @RequestBody ContractUpsertRequest request) {
        return ApiResponse.success("更新成功", contractService.updateContract(id, request));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("contract:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        contractService.deleteContract(id);
        return ApiResponse.success("删除成功", null);
    }
}

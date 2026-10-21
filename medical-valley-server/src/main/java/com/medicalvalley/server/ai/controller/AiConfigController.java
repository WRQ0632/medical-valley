package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.modules.ModelConfigItem;
import com.medicalvalley.server.ai.modules.ModelCatalogItem;
import com.medicalvalley.server.ai.modules.ModelCatalogRequest;
import com.medicalvalley.server.ai.service.ModelCatalogService;
import com.medicalvalley.server.ai.modules.ModelConfigTestRequest;
import com.medicalvalley.server.ai.modules.ModelConfigTestResult;
import com.medicalvalley.server.ai.modules.ModelConfigUpsertRequest;
import com.medicalvalley.server.ai.service.ModelConfigService;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.security.RequirePermission;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 模型配置控制器（管理端）。
 * 权限说明：AuthUser 中 admin:* 权限仅 super 角色持有（park / property 均不含），
 * 读操作用 admin:view，写操作按语义细分 admin:create / admin:update / admin:delete
 * （enable/disable/test 归为 admin:update），无需为 AI 配置单独发明权限值。
 * apiKey 在列表/详情中一律打码回显，只在新增/修改时写入。
 */
@RestController
@RequestMapping("/api/ai/config")
public class AiConfigController {

    private final ModelConfigService modelConfigService;
    private final ModelCatalogService modelCatalogService;

    public AiConfigController(ModelConfigService modelConfigService, ModelCatalogService modelCatalogService) {
        this.modelConfigService = modelConfigService;
        this.modelCatalogService = modelCatalogService;
    }

    /** 读取服务商模型目录，不发送对话请求。 */
    @PostMapping("/models")
    @RequirePermission("admin:update")
    public ApiResponse<List<ModelCatalogItem>> models(@Valid @RequestBody ModelCatalogRequest request) {
        return ApiResponse.success(modelCatalogService.list(request));
    }

    /**
     * 获取模型配置列表（apiKey 打码）。
     * @return 配置列表
     */
    @GetMapping
    @RequirePermission("admin:view")
    public ApiResponse<List<ModelConfigItem>> list() {
        return ApiResponse.success(modelConfigService.list());
    }

    /**
     * 获取模型配置详情（apiKey 打码）。
     * @param id 配置ID
     * @return 配置详情
     */
    @GetMapping("/{id}")
    @RequirePermission("admin:view")
    public ApiResponse<ModelConfigItem> detail(@PathVariable long id) {
        return ApiResponse.success(modelConfigService.get(id));
    }

    /**
     * 新增模型配置（默认不启用，需显式启用切换）。
     * @param request 新增请求
     * @return 新增后的配置
     */
    @PostMapping
    @RequirePermission("admin:create")
    public ApiResponse<ModelConfigItem> create(@Valid @RequestBody ModelConfigUpsertRequest request) {
        return ApiResponse.success("配置创建成功", modelConfigService.create(request));
    }

    /**
     * 修改模型配置（apiKey 传空或打码值表示保持原值）。
     * @param id 配置ID
     * @param request 修改请求
     * @return 修改后的配置
     */
    @PutMapping("/{id}")
    @RequirePermission("admin:update")
    public ApiResponse<ModelConfigItem> update(@PathVariable long id, @Valid @RequestBody ModelConfigUpsertRequest request) {
        return ApiResponse.success("配置更新成功", modelConfigService.update(id, request));
    }

    /**
     * 删除模型配置。
     * @param id 配置ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("admin:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        modelConfigService.delete(id);
        return ApiResponse.success("配置删除成功", null);
    }

    /**
     * 启用指定配置（同时禁用其他配置，保证唯一生效）。
     * @param id 配置ID
     * @return 操作结果
     */
    @PostMapping("/{id}/enable")
    @RequirePermission("admin:update")
    public ApiResponse<Void> enable(@PathVariable long id) {
        modelConfigService.setEnabled(id, true);
        return ApiResponse.success("配置已启用", null);
    }

    /**
     * 禁用指定配置。
     * @param id 配置ID
     * @return 操作结果
     */
    @PostMapping("/{id}/disable")
    @RequirePermission("admin:update")
    public ApiResponse<Void> disable(@PathVariable long id) {
        modelConfigService.setEnabled(id, false);
        return ApiResponse.success("配置已禁用", null);
    }

    /**
     * 连通性测试：用给定配置实际发一次最小 chat 请求。
     * 失败返回 success=false 与原因，不会抛出 500。
     * @param request 测试请求
     * @return 测试结果（含耗时）
     */
    @PostMapping("/test")
    @RequirePermission("admin:update")
    public ApiResponse<ModelConfigTestResult> test(@Valid @RequestBody ModelConfigTestRequest request) {
        return ApiResponse.success(modelConfigService.test(request));
    }
}

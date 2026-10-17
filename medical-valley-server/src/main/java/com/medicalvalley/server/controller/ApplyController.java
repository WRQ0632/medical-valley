package com.medicalvalley.server.controller;

import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.settlement.ApplyMaterialItem;
import com.medicalvalley.server.security.RequirePermission;
import com.medicalvalley.server.service.ApplyMaterialService;
import com.medicalvalley.server.service.ApplyService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
 * 申请控制器
 * 处理入驻申请信息管理相关业务，包括申请的增删改查操作
 *
 * @author Medical Valley
 */
@RestController
@RequestMapping("/api/applies")
public class ApplyController {

    private final ApplyService applyService;
    private final ApplyMaterialService applyMaterialService;

    public ApplyController(ApplyService applyService, ApplyMaterialService applyMaterialService) {
        this.applyService = applyService;
        this.applyMaterialService = applyMaterialService;
    }

    /**
     * 获取申请列表
     * 分页查询申请信息，支持按状态筛选
     *
     * @param status 申请状态筛选条件，可选（如：待审核、已通过、已拒绝）
     * @param page 页码，默认第1页
     * @param pageSize 每页记录数，默认500条（对齐前端全量展示现状）
     * @return ApiResponse 包含申请分页列表数据
     */
    @GetMapping
    @RequirePermission("apply:view")
    public ApiResponse<PageResponse<ApplyItem>> list(
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "500") int pageSize
    ) {
        return ApiResponse.success(applyService.listApplies(status, page, pageSize));
    }

    /**
     * 获取申请详情
     * 根据申请ID查询申请的详细信息
     *
     * @param id 申请唯一标识
     * @return ApiResponse 包含申请详细信息
     */
    @GetMapping("/{id}")
    @RequirePermission("apply:view")
    public ApiResponse<ApplyItem> detail(@PathVariable long id) {
        return ApiResponse.success(applyService.getApply(id));
    }

    /**
     * 创建申请
     * 提交新的入驻申请
     *
     * @param request 申请创建请求参数，包含企业信息、申请类型、申请内容等必填信息
     * @return ApiResponse 包含创建成功的申请信息
     */
    @PostMapping
    @RequirePermission("apply:create")
    public ApiResponse<ApplyItem> create(@Valid @RequestBody ApplyUpsertRequest request) {
        return ApiResponse.success("创建成功", applyService.createApply(request));
    }

    /**
     * 更新申请信息
     * 修改指定申请的信息或状态
     *
     * @param id 申请唯一标识
     * @param request 申请更新请求参数，包含需要修改的字段
     * @return ApiResponse 包含更新后的申请信息
     */
    @PutMapping("/{id}")
    @RequirePermission("apply:update")
    public ApiResponse<ApplyItem> update(@PathVariable long id, @Valid @RequestBody ApplyUpsertRequest request) {
        return ApiResponse.success("更新成功", applyService.updateApply(id, request));
    }

    /**
     * 删除申请
     * 从系统中移除指定的申请记录
     *
     * @param id 申请唯一标识
     * @return ApiResponse 包含操作结果
     */
    @DeleteMapping("/{id}")
    @RequirePermission("apply:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        applyService.deleteApply(id);
        return ApiResponse.success("删除成功", null);
    }

    /**
     * 获取申请补充材料列表
     * 查询指定入驻申请的补充材料元数据（不含文件内容）
     *
     * @param id 申请唯一标识
     * @return ApiResponse 包含材料元数据列表
     */
    @GetMapping("/{id}/materials")
    @RequirePermission("apply:view")
    public ApiResponse<List<ApplyMaterialItem>> materials(@PathVariable long id) {
        return ApiResponse.success(applyMaterialService.listForAdmin(id));
    }

    /**
     * 下载申请补充材料
     * 下载指定入驻申请的材料原件
     *
     * @param id 申请唯一标识
     * @param materialId 材料唯一标识
     * @return 材料二进制内容
     */
    @GetMapping("/{id}/materials/{materialId}/download")
    @RequirePermission("apply:view")
    public ResponseEntity<byte[]> downloadMaterial(@PathVariable long id, @PathVariable long materialId) {
        var material = applyMaterialService.downloadForAdmin(id, materialId);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(material.meta().fileName(), StandardCharsets.UTF_8).build().toString())
            .body(material.content());
    }
}

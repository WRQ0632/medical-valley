package com.medicalvalley.server.ai.controller;

import com.medicalvalley.server.ai.modules.*;
import com.medicalvalley.server.ai.service.KnowledgeDocumentService;
import com.medicalvalley.server.ai.service.KnowledgeService;
import com.medicalvalley.server.common.ApiResponse;
import com.medicalvalley.server.common.PageResponse;
import com.medicalvalley.server.security.RequirePermission;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理端知识文档接口，发布、修改、删除与索引操作均由管理权限保护。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@RestController
@RequestMapping("/api/ai/knowledge/documents")
public class KnowledgeDocumentController {
    private final KnowledgeDocumentService service;
    private final KnowledgeService knowledgeService;

    public KnowledgeDocumentController(KnowledgeDocumentService service, KnowledgeService knowledgeService) {
        this.service = service;
        this.knowledgeService = knowledgeService;
    }

    /**
     * 分页查询知识文档。
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @return 知识文档分页结果
     */
    @GetMapping
    @RequirePermission("admin:view")
    public ApiResponse<PageResponse<KnowledgeDocument>> list(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.success(service.list(page, pageSize));
    }

    /**
     * 上传文档并解析为草稿，发布前由管理员预览解析片段。
     *
     * @param file 原始文档
     * @param request 文档元数据
     * @return 已保存的草稿文档
     * @throws IOException 读取上传文件失败时抛出
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("admin:create")
    public ApiResponse<KnowledgeDocument> upload(@RequestPart("file") MultipartFile file,
            @Valid @RequestPart("metadata") KnowledgeDocumentRequest request) throws IOException {
        return ApiResponse.success("已解析并保存为草稿，请预览后发布", service.upload(file, request));
    }

    /**
     * 查询文档元数据和解析片段供管理员预览。
     *
     * @param id 文档 ID
     * @return 文档及其片段
     */
    @GetMapping("/{id}")
    @RequirePermission("admin:view")
    public ApiResponse<KnowledgeDocumentService.Preview> preview(@PathVariable long id) {
        return ApiResponse.success(service.preview(id));
    }

    /**
     * 修改文档元数据；服务会将文档恢复为草稿状态。
     *
     * @param id 文档 ID
     * @param request 新的文档元数据
     * @return 更新后的文档
     */
    @PutMapping("/{id}")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> update(@PathVariable long id,
            @Valid @RequestBody KnowledgeDocumentRequest request) {
        return ApiResponse.success(service.update(id, request));
    }

    /** 发布文档并停用同标题、同可见范围的旧版本。 */
    @PostMapping("/{id}/publish")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> publish(@PathVariable long id) {
        return ApiResponse.success(service.status(id, "published"));
    }

    /** 停用指定知识文档。 */
    @PostMapping("/{id}/disable")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> disable(@PathVariable long id) {
        return ApiResponse.success(service.status(id, "disabled"));
    }

    /** 删除文档及其关联片段。 */
    @DeleteMapping("/{id}")
    @RequirePermission("admin:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ApiResponse.success(null);
    }

    /**
     * 下载管理员有权访问的原始文档。
     *
     * @param id 文档 ID
     * @return 文件下载响应
     */
    @GetMapping("/{id}/download")
    @RequirePermission("admin:view")
    public ResponseEntity<byte[]> download(@PathVariable long id) {
        var document = service.require(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(document.filename(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
            .body(service.original(id));
    }

    /** 查询知识索引当前状态。 */
    @GetMapping("/index-status")
    @RequirePermission("admin:view")
    public ApiResponse<KnowledgeService.IndexStatus> indexStatus() {
        return ApiResponse.success(knowledgeService.status());
    }

    /** 安排后台重建知识索引，不在当前请求中等待重建完成。 */
    @PostMapping("/reindex")
    @RequirePermission("admin:update")
    public ApiResponse<Void> reindex() {
        knowledgeService.invalidate();
        return ApiResponse.success("已安排后台重建索引", null);
    }
}

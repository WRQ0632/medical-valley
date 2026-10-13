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

@RestController
@RequestMapping("/api/ai/knowledge/documents")
public class KnowledgeDocumentController {
    private final KnowledgeDocumentService service;
    private final KnowledgeService knowledgeService;

    public KnowledgeDocumentController(KnowledgeDocumentService service, KnowledgeService knowledgeService) {
        this.service = service;
        this.knowledgeService = knowledgeService;
    }

    @GetMapping
    @RequirePermission("admin:view")
    public ApiResponse<PageResponse<KnowledgeDocument>> list(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.success(service.list(page, pageSize));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("admin:create")
    public ApiResponse<KnowledgeDocument> upload(@RequestPart("file") MultipartFile file,
            @Valid @RequestPart("metadata") KnowledgeDocumentRequest request) throws IOException {
        return ApiResponse.success("已解析并保存为草稿，请预览后发布", service.upload(file, request));
    }

    @GetMapping("/{id}")
    @RequirePermission("admin:view")
    public ApiResponse<KnowledgeDocumentService.Preview> preview(@PathVariable long id) {
        return ApiResponse.success(service.preview(id));
    }

    @PutMapping("/{id}")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> update(@PathVariable long id,
            @Valid @RequestBody KnowledgeDocumentRequest request) {
        return ApiResponse.success(service.update(id, request));
    }

    @PostMapping("/{id}/publish")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> publish(@PathVariable long id) {
        return ApiResponse.success(service.status(id, "published"));
    }

    @PostMapping("/{id}/disable")
    @RequirePermission("admin:update")
    public ApiResponse<KnowledgeDocument> disable(@PathVariable long id) {
        return ApiResponse.success(service.status(id, "disabled"));
    }

    @DeleteMapping("/{id}")
    @RequirePermission("admin:delete")
    public ApiResponse<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ApiResponse.success(null);
    }

    @GetMapping("/{id}/download")
    @RequirePermission("admin:view")
    public ResponseEntity<byte[]> download(@PathVariable long id) {
        var document = service.require(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(document.filename(), java.nio.charset.StandardCharsets.UTF_8).build().toString())
            .body(service.original(id));
    }

    @GetMapping("/index-status")
    @RequirePermission("admin:view")
    public ApiResponse<KnowledgeService.IndexStatus> indexStatus() {
        return ApiResponse.success(knowledgeService.status());
    }

    @PostMapping("/reindex")
    @RequirePermission("admin:update")
    public ApiResponse<Void> reindex() {
        knowledgeService.invalidate();
        return ApiResponse.success("已安排后台重建索引", null);
    }
}

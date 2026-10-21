package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 知识文档元数据请求；可见范围仅允许公开或管理端内部使用。
 *
 * @param title 文档标题
 * @param category 文档分类
 * @param version 文档版本
 * @param visibility 可见范围，取值为 public 或 internal
 * @author Medical Valley
 * @date 2026/10/16
 */
public record KnowledgeDocumentRequest(
        @NotBlank @Size(max = 128) String title,
        @NotBlank @Size(max = 64) String category,
        @NotBlank @Size(max = 32) String version,
        @Pattern(regexp = "public|internal") @NotBlank String visibility) {}

package com.medicalvalley.server.ai.modules;

/** 列表不返回正文或原文件；预览通过独立接口获取。 */
public record KnowledgeDocument(long id, String title, String category, String version,
        String visibility, String status, String filename, long fileSize, int chunkCount,
        String createdAt, String updatedAt) {}

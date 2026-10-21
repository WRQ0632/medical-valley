package com.medicalvalley.server.ai.modules;

/**
 * 知识库公告条目（RAG ingest 用）。
 * @param title 公告标题
 * @param content 公告内容
 */
public record KnowledgeNotice(long id, String title, String content) {
}

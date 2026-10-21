package com.medicalvalley.server.ai.modules;

/**
 * 知识文档拆分后保存的检索片段。
 *
 * @param id 片段主键
 * @param documentId 所属文档 ID
 * @param ordinal 片段在文档中的顺序
 * @param location 片段所在页码或章节
 * @param content 片段正文
 * @author Medical Valley
 * @date 2026/10/16
 */
public record KnowledgeChunk(long id, long documentId, int ordinal, String location, String content) {}

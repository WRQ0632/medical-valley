package com.medicalvalley.server.ai.modules;

/**
 * 模型配置完整数据行（内部使用，apiKey 未打码）。
 * @param id 配置ID
 * @param name 配置名称
 * @param baseUrl OpenAI 兼容接口地址
 * @param apiKey API Key（明文，仅限服务端内部使用）
 * @param chatModel 对话模型名
 * @param embeddingModel 向量模型名（可空，空则无 RAG）
 * @param enabled 是否启用
 * @param createdAt 创建时间
 * @param updatedAt 更新时间
 */
public record ModelConfigRow(
    long id,
    String name,
    String baseUrl,
    String apiKey,
    String chatModel,
    String embeddingModel,
    boolean enabled,
    String createdAt,
    String updatedAt
) {
}

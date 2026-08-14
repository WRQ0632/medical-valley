package com.medicalvalley.server.ai.modules;

/**
 * 模型配置视图（对外返回，apiKey 已打码）。
 * @param id 配置ID
 * @param name 配置名称
 * @param baseUrl OpenAI 兼容接口地址
 * @param apiKey 打码后的 API Key（如 sk-****1234）
 * @param chatModel 对话模型名
 * @param embeddingModel 向量模型名
 * @param enabled 是否启用
 * @param createdAt 创建时间
 * @param updatedAt 更新时间
 */
public record ModelConfigItem(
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

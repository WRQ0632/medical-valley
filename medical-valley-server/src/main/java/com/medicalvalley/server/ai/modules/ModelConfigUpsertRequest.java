package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;

/**
 * 模型配置新增/修改请求。
 * apiKey 只在新增/修改时写入：修改时传空或打码值（含 ****）表示保持原值不变。
 * @param name 配置名称
 * @param baseUrl OpenAI 兼容接口地址
 * @param apiKey API Key
 * @param chatModel 对话模型名
 * @param embeddingModel 向量模型名（可空）
 */
public record ModelConfigUpsertRequest(
    @NotBlank(message = "配置名称不能为空") String name,
    @NotBlank(message = "接口地址不能为空") String baseUrl,
    String apiKey,
    @NotBlank(message = "对话模型名不能为空") String chatModel,
    String embeddingModel
) {
}

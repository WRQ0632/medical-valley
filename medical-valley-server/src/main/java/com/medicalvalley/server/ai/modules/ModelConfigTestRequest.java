package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;

/**
 * 模型连通性测试请求。
 * apiKey 为空或打码值时，若指定 id 则使用该配置的已存 Key。
 * @param id 已存配置ID（可空）
 * @param baseUrl OpenAI 兼容接口地址
 * @param apiKey API Key
 * @param chatModel 对话模型名
 */
public record ModelConfigTestRequest(
    Long id,
    @NotBlank(message = "接口地址不能为空") String baseUrl,
    String apiKey,
    @NotBlank(message = "对话模型名不能为空") String chatModel
) {
}

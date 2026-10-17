package com.medicalvalley.server.ai.modules;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 查询兼容服务的模型目录，不发起聊天或向量请求。 */
public record ModelCatalogRequest(
        Long id,
        @NotBlank(message = "请填写接口地址") @Size(max = 256) String baseUrl,
        @Size(max = 128) String apiKey) {}

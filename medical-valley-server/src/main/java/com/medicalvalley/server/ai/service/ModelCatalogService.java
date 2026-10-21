package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.mapper.AiModelConfigMapper;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.modules.ModelCatalogItem;
import com.medicalvalley.server.ai.modules.ModelCatalogRequest;

import java.net.URI;
import java.util.List;

import org.springframework.stereotype.Service;

/**
 * 校验模型目录请求并转发到兼容服务；不会发起聊天或向量调用。
 * 已保存的密钥仅能用于原配置地址，避免将凭证转发到新地址。
 *
 * @author Medical Valley
 * @date 2026/10/16
 */
@Service
public class ModelCatalogService {
    private final AiModelConfigMapper configs;
    private final ModelCatalogClient client;
    private final AiProperties properties;

    public ModelCatalogService(AiModelConfigMapper configs, ModelCatalogClient client, AiProperties properties) {
        this.configs = configs;
        this.client = client;
        this.properties = properties;
    }

    /**
     * 查询服务商声明的模型目录，并复用或校验请求中的 API Key。
     *
     * @param request 目录查询参数
     * @return 服务端返回的模型条目
     * @throws IllegalArgumentException 地址、凭证或配置不合法时抛出
     */
    public List<ModelCatalogItem> list(ModelCatalogRequest request) {
        properties.requireExternalCalls();
        String baseUrl = request.baseUrl().trim();
        // 先校验地址，再处理凭证；已保存的密钥只允许发往原配置地址。
        ModelCatalogClient.modelsUri(baseUrl);
        String key = request.apiKey() == null ? "" : request.apiKey().trim();
        if (key.isEmpty() || key.contains("****")) {
            if (request.id() == null) throw new IllegalArgumentException("请填写 API Key");
            var row = configs.findById(request.id());
            if (row == null) throw new IllegalArgumentException("模型配置不存在");
            if (!canonical(baseUrl).equals(canonical(row.baseUrl()))) {
                throw new IllegalArgumentException("接口地址已更换，请填写新密钥");
            }
            key = row.apiKey();
        }
        if (key == null || key.isBlank() || key.chars().anyMatch(c -> c < 33 || c > 126)) {
            throw new IllegalArgumentException("请填写有效的 API Key");
        }
        return client.list(baseUrl, key);
    }

    private static URI canonical(String baseUrl) {
        return ModelCatalogClient.modelsUri(baseUrl);
    }
}

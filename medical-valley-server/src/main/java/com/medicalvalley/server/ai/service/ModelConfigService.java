package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.mapper.AiModelConfigMapper;
import com.medicalvalley.server.ai.modules.ModelConfigItem;
import com.medicalvalley.server.ai.modules.ModelConfigRow;
import com.medicalvalley.server.ai.modules.ModelConfigTestRequest;
import com.medicalvalley.server.ai.modules.ModelConfigTestResult;
import com.medicalvalley.server.ai.modules.ModelConfigUpsertRequest;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 模型配置管理服务。
 * 提供配置的增删改查、启用切换（同时只启用一条）与连通性测试；
 * 对外的列表/详情中 apiKey 一律打码，只在新增/修改时写入。
 */
@Service
public class ModelConfigService {

    private final AiModelConfigMapper modelConfigMapper;
    private final AiChatModelFactory modelFactory;
    private final KnowledgeService knowledgeService;
    private final AiProperties properties;

    public ModelConfigService(
            AiModelConfigMapper modelConfigMapper,
            AiChatModelFactory modelFactory,
            KnowledgeService knowledgeService, AiProperties properties) {
        this.modelConfigMapper = modelConfigMapper;
        this.modelFactory = modelFactory;
        this.knowledgeService = knowledgeService;
        this.properties = properties;
    }

    /**
     * 查询全部模型配置（apiKey 打码）。
     * @return 配置列表
     */
    public List<ModelConfigItem> list() {
        return modelConfigMapper.listAll().stream().map(this::toItem).toList();
    }

    /**
     * 查询配置详情（apiKey 打码）。
     * @param id 配置ID
     * @return 配置视图
     * @throws IllegalArgumentException 配置不存在时抛出
     */
    public ModelConfigItem get(long id) {
        return toItem(requireRow(id));
    }

    /**
     * 新增模型配置。enabled=true 时同时禁用其他配置。
     * @param request 新增请求
     * @return 新增后的配置视图
     */
    @Transactional
    public ModelConfigItem create(ModelConfigUpsertRequest request) {
        modelConfigMapper.insert(
            request.name().trim(),
            request.baseUrl().trim(),
            request.apiKey() == null ? "" : request.apiKey().trim(),
            request.chatModel().trim(),
            normalizeEmbeddingModel(request.embeddingModel()),
            false // 新增默认不启用，需显式做启用切换
        );
        ModelConfigRow row = requireRow(modelConfigMapper.lastInsertId());
        refreshModels();
        return toItem(row);
    }

    /**
     * 修改模型配置。apiKey 传空或打码值（含 ****）时保持原值不变。
     * 元数据编辑不修改启用状态，避免将旧快照覆盖到并发启用切换。
     * 修改当前启用中的配置后，模型实例与向量库缓存失效重建。
     * @param id 配置ID
     * @param request 修改请求
     * @return 修改后的配置视图
     */
    @Transactional
    public ModelConfigItem update(long id, ModelConfigUpsertRequest request) {
        ModelConfigRow existing = requireRow(id);
        String apiKey = request.apiKey();
        if (apiKey == null || apiKey.isBlank() || apiKey.contains("****")) {
            apiKey = existing.apiKey();
        } else {
            apiKey = apiKey.trim();
        }
        ModelConfigRow row = new ModelConfigRow(
            id,
            request.name().trim(),
            request.baseUrl().trim(),
            apiKey,
            request.chatModel().trim(),
            normalizeEmbeddingModel(request.embeddingModel()),
            existing.enabled(),
            null,
            null
        );
        modelConfigMapper.update(row);
        refreshModels();
        return toItem(requireRow(id));
    }

    /**
     * 删除模型配置。
     * @param id 配置ID
     */
    @Transactional
    public void delete(long id) {
        requireRow(id);
        modelConfigMapper.delete(id);
        refreshModels();
    }

    /**
     * 启用/禁用切换。启用某条时先禁用全部，保证同时只有一条生效。
     * @param id 配置ID
     * @param enabled 是否启用
     */
    @Transactional
    public void setEnabled(long id, boolean enabled) {
        requireRow(id);
        if (enabled) {
            modelConfigMapper.disableAll();
        }
        modelConfigMapper.updateEnabled(id, enabled);
        refreshModels();
    }

    /**
     * 连通性测试：用给定配置实际发一次最小 chat 请求。
     * 任何异常都收敛为 success=false 的结果，不向上抛出（避免 500）。
     * @param request 测试请求（apiKey 为空或打码值时用 id 对应配置的已存 Key）
     * @return 测试结果（含耗时）
     */
    public ModelConfigTestResult test(ModelConfigTestRequest request) {
        properties.requireExternalCalls();
        String apiKey = request.apiKey();
        if ((apiKey == null || apiKey.isBlank() || apiKey.contains("****")) && request.id() != null) {
            ModelConfigRow row = modelConfigMapper.findById(request.id());
            if (row != null) {
                apiKey = row.apiKey();
            }
        }
        long start = System.currentTimeMillis();
        try {
            ChatModel model = OpenAiChatModel.builder()
                .baseUrl(request.baseUrl().trim())
                .apiKey(apiKey == null ? "" : apiKey)
                .modelName(request.chatModel().trim())
                .maxTokens(5)
                .timeout(Duration.ofSeconds(15))
                .build();
            model.chat("ping");
            return new ModelConfigTestResult(true, "连接成功，模型响应正常", System.currentTimeMillis() - start);
        } catch (Exception e) {
            return new ModelConfigTestResult(false, "连接失败：" + rootMessage(e), System.currentTimeMillis() - start);
        }
    }

    /**
     * 配置变更后使模型实例与向量库缓存失效。
     */
    private void refreshModels() {
        modelFactory.invalidate();
        knowledgeService.invalidateAfterCommit();
    }

    private ModelConfigRow requireRow(long id) {
        ModelConfigRow row = modelConfigMapper.findById(id);
        if (row == null) {
            throw new IllegalArgumentException("模型配置不存在");
        }
        return row;
    }

    private ModelConfigItem toItem(ModelConfigRow row) {
        return new ModelConfigItem(
            row.id(), row.name(), row.baseUrl(), maskApiKey(row.apiKey()),
            row.chatModel(), row.embeddingModel(), row.enabled(), row.createdAt(), row.updatedAt()
        );
    }

    private static String normalizeEmbeddingModel(String embeddingModel) {
        return embeddingModel == null || embeddingModel.isBlank() ? null : embeddingModel.trim();
    }

    /**
     * apiKey 打码：保留前 3 位与后 4 位，中间以 **** 代替（如 sk-****1234）。
     */
    static String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return "";
        }
        if (apiKey.length() <= 7) {
            return "****";
        }
        return apiKey.substring(0, 3) + "****" + apiKey.substring(apiKey.length() - 4);
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }
}

package com.medicalvalley.server.ai.config;

import com.medicalvalley.server.ai.mapper.AiModelConfigMapper;
import com.medicalvalley.server.ai.modules.ModelConfigRow;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 模型工厂。
 * 按 mv_model_config 表的 enabled 行动态构建并缓存 ChatModel / EmbeddingModel；
 * 配置变更后由 ModelConfigService 调用 {@link #invalidate()} 失效，下次使用时重建。
 * 不使用 LangChain4j 的 spring-boot starter 自动装配（其强制 yml 静态配置 api-key，
 * 与本项目「模型配置入库、运行时动态构建」方案冲突）。
 */
@Component
@EnableConfigurationProperties(AiProperties.class)
public class AiChatModelFactory {

    private final AiModelConfigMapper modelConfigMapper;
    private final AiProperties properties;

    /** 当前生效配置与构建出的模型实例（按配置行 equals 缓存） */
    private volatile BuiltModels cached;

    public AiChatModelFactory(AiModelConfigMapper modelConfigMapper, AiProperties properties) {
        this.modelConfigMapper = modelConfigMapper;
        this.properties = properties;
    }

    /**
     * 获取当前启用配置对应的模型实例，无启用配置时返回 null。
     * @return 构建好的模型组合；无启用配置返回 null
     */
    public synchronized BuiltModels models() {
        if (!properties.isExternalCallsEnabled()) { cached = null; return null; }
        ModelConfigRow row = modelConfigMapper.findEnabled();
        if (row == null) {
            cached = null;
            return null;
        }
        if (cached != null && cached.config().equals(row)) {
            return cached;
        }
        cached = build(row);
        return cached;
    }

    /**
     * 使缓存失效（配置新增/修改/删除/启用切换后调用），下次使用时按最新配置重建。
     */
    public synchronized void invalidate() {
        cached = null;
    }

    /**
     * 按配置行构建模型实例。
     */
    private BuiltModels build(ModelConfigRow row) {
        StreamingChatModel chatModel = OpenAiStreamingChatModel.builder()
            .baseUrl(row.baseUrl())
            .apiKey(row.apiKey())
            .modelName(row.chatModel())
            .timeout(Duration.ofSeconds(60))
            .build();

        EmbeddingModel embeddingModel = null;
        if (row.embeddingModel() != null && !row.embeddingModel().isBlank()) {
            embeddingModel = OpenAiEmbeddingModel.builder()
                .baseUrl(row.baseUrl())
                .apiKey(row.apiKey())
                .modelName(row.embeddingModel())
                .timeout(Duration.ofSeconds(60))
                .build();
        }
        return new BuiltModels(row, chatModel, embeddingModel);
    }

    /**
     * 一组构建好的模型实例。
     * @param config 来源配置行
     * @param chatModel 流式对话模型
     * @param embeddingModel 向量模型（未配置 embedding_model 时为 null，RAG 降级关闭）
     */
    public record BuiltModels(ModelConfigRow config, StreamingChatModel chatModel, EmbeddingModel embeddingModel) {
    }
}

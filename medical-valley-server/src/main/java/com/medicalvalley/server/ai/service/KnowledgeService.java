package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.mapper.AiKnowledgeMapper;
import com.medicalvalley.server.ai.modules.KnowledgeNotice;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

/**
 * AI 知识库服务（RAG）。
 * 知识来源：已发布公告（标题 + 内容）+ classpath:ai-knowledge/ 下的 markdown 文档。
 * 向量库为 InMemoryEmbeddingStore，首次构建后序列化到文件（默认 data/ai-embedding-store.ser），
 * 重启后直接加载避免重算；模型配置变更时 {@link #invalidate()} 删除缓存与文件、按需重建。
 * 启用配置未设置 embedding_model 或 embedding 构建失败时，优雅降级为无 RAG 直答（返回 null）。
 */
@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);

    /** 单条公告内容 ingest 的最大长度 */
    private static final int NOTICE_CONTENT_LIMIT = 2000;

    private final AiChatModelFactory modelFactory;
    private final AiKnowledgeMapper knowledgeMapper;
    private final AiProperties properties;

    private volatile ContentRetriever cachedRetriever;
    private volatile boolean buildFailed;

    public KnowledgeService(
            AiChatModelFactory modelFactory,
            AiKnowledgeMapper knowledgeMapper,
            AiProperties properties) {
        this.modelFactory = modelFactory;
        this.knowledgeMapper = knowledgeMapper;
        this.properties = properties;
    }

    /**
     * 获取内容检索器。无可用向量模型或构建失败时返回 null（无 RAG 直答）。
     * @return 内容检索器；不可用时返回 null
     */
    public ContentRetriever retriever() {
        if (cachedRetriever != null || buildFailed) {
            return cachedRetriever;
        }
        synchronized (this) {
            if (cachedRetriever == null && !buildFailed) {
                cachedRetriever = build();
            }
            return cachedRetriever;
        }
    }

    /**
     * 使缓存失效并删除序列化文件（模型配置变更后调用，避免旧向量维度不匹配）。
     */
    public synchronized void invalidate() {
        cachedRetriever = null;
        buildFailed = false;
        try {
            Files.deleteIfExists(Path.of(properties.getStoreFile()));
        } catch (IOException e) {
            log.warn("删除向量库缓存文件失败: {}", e.getMessage());
        }
    }

    /**
     * 构建内容检索器：加载或重建向量库。
     */
    private ContentRetriever build() {
        AiChatModelFactory.BuiltModels models = modelFactory.models();
        if (models == null || models.embeddingModel() == null) {
            log.info("未配置向量模型，RAG 降级为关闭");
            buildFailed = true; // 配置不变期间不重复尝试
            return null;
        }
        EmbeddingModel embeddingModel = models.embeddingModel();
        Path storePath = Path.of(properties.getStoreFile());

        InMemoryEmbeddingStore<TextSegment> store = loadFromFile(storePath);
        if (store == null) {
            store = rebuild(embeddingModel, storePath);
            if (store == null) {
                return null;
            }
        }
        return EmbeddingStoreContentRetriever.builder()
            .embeddingStore(store)
            .embeddingModel(embeddingModel)
            .maxResults(4)
            .minScore(0.6)
            .build();
    }

    private InMemoryEmbeddingStore<TextSegment> loadFromFile(Path storePath) {
        if (!Files.exists(storePath)) {
            return null;
        }
        try {
            log.info("从文件加载向量库: {}", storePath);
            return InMemoryEmbeddingStore.fromFile(storePath);
        } catch (Exception e) {
            log.warn("向量库缓存文件加载失败，将重建: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 重建向量库：采集知识片段 → 批量 embedding → 序列化到文件。
     */
    private InMemoryEmbeddingStore<TextSegment> rebuild(EmbeddingModel embeddingModel, Path storePath) {
        List<TextSegment> segments = collectSegments();
        InMemoryEmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
        if (segments.isEmpty()) {
            log.info("知识库为空，跳过 embedding 构建");
            return store;
        }
        try {
            log.info("构建知识库向量：共 {} 个片段", segments.size());
            List<Embedding> embeddings = embeddingModel.embedAll(segments).content();
            store.addAll(embeddings, segments);
            if (storePath.getParent() != null) {
                Files.createDirectories(storePath.getParent());
            }
            store.serializeToFile(storePath);
            return store;
        } catch (Exception e) {
            log.error("知识库 embedding 构建失败，降级为无 RAG 直答: {}", e.getMessage());
            buildFailed = true;
            return null;
        }
    }

    /**
     * 采集知识片段：已发布公告（带标题）+ classpath:ai-knowledge/ 下的 markdown 文档（按空行分段）。
     */
    private List<TextSegment> collectSegments() {
        List<TextSegment> segments = new ArrayList<>();

        for (KnowledgeNotice notice : knowledgeMapper.listPublishedNotices()) {
            String content = notice.content() == null ? "" : notice.content();
            if (content.length() > NOTICE_CONTENT_LIMIT) {
                content = content.substring(0, NOTICE_CONTENT_LIMIT);
            }
            segments.add(TextSegment.from("公告标题：" + notice.title() + "\n公告内容：" + content));
        }

        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:ai-knowledge/*.md");
            for (Resource resource : resources) {
                String text = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                Arrays.stream(text.split("\\n\\s*\\n"))
                    .map(String::trim)
                    .filter(chunk -> chunk.length() >= 10)
                    .map(TextSegment::from)
                    .forEach(segments::add);
            }
        } catch (IOException e) {
            log.warn("加载 ai-knowledge 文档失败: {}", e.getMessage());
        }
        return segments;
    }
}

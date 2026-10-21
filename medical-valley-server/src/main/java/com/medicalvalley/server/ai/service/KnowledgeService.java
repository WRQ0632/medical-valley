package com.medicalvalley.server.ai.service;

import static dev.langchain4j.store.embedding.filter.MetadataFilterBuilder.metadataKey;

import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.mapper.AiKnowledgeMapper;
import com.medicalvalley.server.ai.mapper.KnowledgeDocumentMapper;
import com.medicalvalley.server.ai.modules.KnowledgeSource;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 索引可从原文重建。权限在检索前过滤，结果再次检查当前发布状态。
 */
@Service
public class KnowledgeService implements DisposableBean {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    private final AiChatModelFactory modelFactory;
    private final AiKnowledgeMapper noticeMapper;
    private final KnowledgeDocumentMapper documentMapper;
    private final AiProperties properties;
    private final KnowledgeDocumentParser parser;
    private final Object buildLock = new Object();
    private final AtomicLong generation = new AtomicLong();
    private final AtomicBoolean queued = new AtomicBoolean();
    private final java.util.concurrent.ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "knowledge-index");
        thread.setDaemon(true);
        return thread;
    });
    private volatile Snapshot snapshot;
    private volatile IndexStatus indexStatus = new IndexStatus("pending", "等待建立索引", "", 0);

    private record Snapshot(InMemoryEmbeddingStore<TextSegment> store, EmbeddingModel model, String fingerprint) {
    }

    /**
     * 当前知识索引的状态及已构建文本块数量。
     */
    public record IndexStatus(String state, String message, String updatedAt, int chunkCount) {
    }

    /**
     * 可供管理端预览的知识源及其解析章节。
     */
    public record SourcePreview(String title, String version, List<KnowledgeDocumentParser.Part> sections) {
    }

    public KnowledgeService(AiChatModelFactory modelFactory, AiKnowledgeMapper noticeMapper,
                            KnowledgeDocumentMapper documentMapper, AiProperties properties, KnowledgeDocumentParser parser) {
        this.modelFactory = modelFactory;
        this.noticeMapper = noticeMapper;
        this.documentMapper = documentMapper;
        this.properties = properties;
        this.parser = parser;
    }

    /**
     * 返回当前知识索引状态快照。
     *
     * @return 当前索引状态和文本块数量
     */
    public IndexStatus status() {
        return indexStatus;
    }

    /**
     * 创建按助手范围检索并在返回前复核来源权限和发布状态的检索器。
     *
     * @param scope 助手使用范围，仅支持 park 或 settlement
     * @return 知识检索器；向量模型未配置时返回 {@code null}
     */
    public ContentRetriever retriever(String scope) {
        if (!List.of("park", "settlement").contains(scope)) throw new IllegalArgumentException("无效的助手类型");
        if (!properties.isExternalCallsEnabled()) return null;
        var models = modelFactory.models();
        if (models == null || models.embeddingModel() == null) return null;
        return query -> {
            Snapshot current = buildSnapshot();
            if (current == null) throw new IllegalStateException("知识库暂不可用，请检查向量模型配置");
            var search = EmbeddingSearchRequest.builder().queryEmbedding(current.model().embed(query.text()).content())
                    .maxResults(8).minScore(0.6)
                    .filter("settlement".equals(scope) ? metadataKey("visibility").isEqualTo("public") : null).build();
            return current.store().search(search).matches().stream().map(match -> match.embedded())
                    .filter(segment -> isCurrent(segment, scope)).limit(4).map(Content::from).toList();
        };
    }

    /**
     * 等当前事务提交后使索引失效，避免后台任务读取未提交的文档状态。
     */
    public void invalidateAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidate();
                }
            });
        } else invalidate();
    }

    /**
     * 使当前索引失效，并将重建任务交给后台单线程执行器。
     */
    public void invalidate() {
        generation.incrementAndGet();
        snapshot = null;
        setStatus("pending", "资料已更新，等待重建", 0);
        queueRebuild();
    }

    private void queueRebuild() {
        if (!queued.compareAndSet(false, true)) return;
        executor.submit(() -> {
            long started = generation.get();
            try {
                if (properties.isEnabled() && !properties.isMock()) buildSnapshot();
                    // mock/未启用时不建索引，置为可区分状态而非停留在「等待建立索引」
                else if (!properties.isEnabled()) setStatus("disabled", "AI 功能未启用，不建立索引", 0);
                else setStatus("disabled", "演示模式（mock）不建立索引，配置真实模型并关闭 mock 后自动建立", 0);
            } catch (IllegalStateException e) {
                // 构建期间发生新失效时按设计中断（finally 会重排队），invalidate 已置 pending，不算失败
                if (started != generation.get()) log.debug("索引构建被新的资料变更打断，已重新排队");
                else {
                    setStatus("failed", "索引建立失败，请检查模型连接后重试", 0);
                    log.warn("知识库索引建立失败", e);
                }
            } catch (Exception e) {
                setStatus("failed", "索引建立失败，请检查模型连接后重试", 0);
                log.warn("知识库索引建立失败", e);
            } finally {
                queued.set(false);
                if (started != generation.get()) queueRebuild();
            }
        });
    }

    private Snapshot buildSnapshot() {
        synchronized (buildLock) {
            long currentGeneration = generation.get();
            var models = modelFactory.models();
            if (models == null || models.embeddingModel() == null) {
                setStatus("unconfigured", "请在 AI 设置中启用向量模型", 0);
                return null;
            }
            List<TextSegment> segments = collectSegments();
            // 每次校验内容摘要，覆盖重启、其他实例修改以及同秒更新。
            String fingerprint = digest(models.config().toString() + segments.toString());
            if (snapshot != null && snapshot.fingerprint().equals(fingerprint)) return snapshot;
            setStatus("building", "正在建立索引", segments.size());
            Path storePath = Path.of(properties.getStoreFile());
            Path digestPath = Path.of(properties.getStoreFile() + ".sha256");
            InMemoryEmbeddingStore<TextSegment> store = null;
            try {
                if (Files.exists(storePath) && Files.exists(digestPath) && Files.readString(digestPath).equals(fingerprint))
                    store = InMemoryEmbeddingStore.fromFile(storePath);
            } catch (Exception e) {
                log.warn("索引缓存无法读取，将从原文重建");
            }
            if (store == null) {
                store = new InMemoryEmbeddingStore<>();
                for (int start = 0; start < segments.size(); start += 32) {
                    var batch = segments.subList(start, Math.min(start + 32, segments.size()));
                    store.addAll(models.embeddingModel().embedAll(batch).content(), batch);
                    if (currentGeneration != generation.get()) throw new IllegalStateException("资料正在更新，请重试");
                }
                try {
                    if (storePath.getParent() != null) Files.createDirectories(storePath.getParent());
                    Files.deleteIfExists(digestPath);
                    store.serializeToFile(storePath);
                    Files.writeString(digestPath, fingerprint);
                } catch (Exception e) {
                    log.warn("索引缓存保存失败，当前进程继续使用内存索引");
                }
            }
            if (currentGeneration != generation.get()) throw new IllegalStateException("资料正在更新，请重试");
            snapshot = new Snapshot(store, models.embeddingModel(), fingerprint);
            setStatus("ready", "索引已就绪", segments.size());
            return snapshot;
        }
    }

    private List<TextSegment> collectSegments() {
        List<TextSegment> segments = new ArrayList<>();
        for (var document : documentMapper.published()) {
            for (var chunk : documentMapper.chunks(document.id())) {
                segments.add(segment("document", String.valueOf(document.id()), document.title(), document.version(),
                        chunk.location(), document.visibility(), chunk.content()));
            }
        }
        for (var notice : noticeMapper.listPublishedNotices()) {
            if (notice.content() == null || notice.content().isBlank()) continue;
            for (var part : parser.parse("notice.md", notice.content().getBytes(StandardCharsets.UTF_8)))
                segments.add(segment("notice", String.valueOf(notice.id()), notice.title(), "公告", part.location(), "public", part.text()));
        }
        try {
            for (var resource : new PathMatchingResourcePatternResolver().getResources("classpath*:ai-knowledge/*.md")) {
                try (var input = resource.getInputStream()) {
                    for (var part : parser.parse(resource.getFilename(), input.readAllBytes()))
                        segments.add(segment("builtin", resource.getFilename(), resource.getFilename(), "内置", part.location(), "public", part.text()));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("内置知识加载失败", e);
        }
        return segments;
    }

    private TextSegment segment(String kind, String id, String title, String version, String location, String visibility, String text) {
        Metadata metadata = new Metadata().put("kind", kind).put("sourceId", id).put("title", title)
                .put("version", version).put("location", location).put("visibility", visibility);
        return TextSegment.from("来源：《" + title + "》；版本：" + version + "；位置：" + location + "\n" + text, metadata);
    }

    private boolean isCurrent(TextSegment segment, String scope) {
        var metadata = segment.metadata();
        if ("settlement".equals(scope) && !"public".equals(metadata.getString("visibility"))) return false;
        String kind = metadata.getString("kind");
        if ("builtin".equals(kind)) return true;
        long id;
        try {
            id = Long.parseLong(metadata.getString("sourceId"));
        } catch (Exception e) {
            return false;
        }
        if ("notice".equals(kind)) return noticeMapper.publishedNotice(id) != null;
        var document = documentMapper.get(id);
        return document != null && "published".equals(document.status())
                && document.visibility().equals(metadata.getString("visibility")) && document.version().equals(metadata.getString("version"));
    }

    /**
     * 将检索内容转换为去重后的来源摘要，供聊天引用展示。
     *
     * @param contents 检索到的内容
     * @return 去重后的来源摘要
     */
    public List<KnowledgeSource> sources(List<Content> contents) {
        return contents.stream().map(content -> {
            var segment = content.textSegment();
            var metadata = segment.metadata();
            return new KnowledgeSource(metadata.getString("kind"), metadata.getString("sourceId"), metadata.getString("title"),
                    metadata.getString("version"), metadata.getString("location"), segment.text().substring(0, Math.min(300, segment.text().length())));
        }).distinct().toList();
    }

    /**
     * 点击引用时实时复核来源状态与当前身份的可见范围。
     *
     * @param kind  来源类型
     * @param id    来源 ID
     * @param scope 助手使用范围
     * @return 来源文本及章节位置
     */
    public SourcePreview source(String kind, String id, String scope) {
        if (!List.of("park", "settlement").contains(scope)) throw new SecurityException("无效的资料访问身份");
        if ("document".equals(kind)) {
            var document = documentMapper.get(parseId(id));
            if (document == null || !"published".equals(document.status())
                    || ("settlement".equals(scope) && !"public".equals(document.visibility())))
                throw new SecurityException("资料已停用或您没有查看权限");
            return new SourcePreview(document.title(), document.version(), documentMapper.chunks(document.id()).stream()
                    .map(chunk -> new KnowledgeDocumentParser.Part(chunk.location(), chunk.content())).toList());
        }
        if ("notice".equals(kind)) {
            var notice = noticeMapper.publishedNotice(parseId(id));
            if (notice == null) throw new SecurityException("公告已撤回或不存在");
            return new SourcePreview(notice.title(), "公告", List.of(new KnowledgeDocumentParser.Part("正文", notice.content())));
        }
        if ("builtin".equals(kind) && id.matches("[a-zA-Z0-9_-]+\\.md")) {
            try {
                for (var resource : new PathMatchingResourcePatternResolver().getResources("classpath*:ai-knowledge/*.md")) {
                    if (id.equals(resource.getFilename())) {
                        try (var input = resource.getInputStream()) {
                            return new SourcePreview(id, "内置", parser.parse(id, input.readAllBytes()));
                        }
                    }
                }
            } catch (Exception e) {
                throw new IllegalStateException("资料读取失败", e);
            }
        }
        throw new IllegalArgumentException("资料不存在");
    }

    private long parseId(String id) {
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("无效的资料编号");
        }
    }

    private String digest(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void setStatus(String state, String message, int chunkCount) {
        indexStatus = new IndexStatus(state, message, LocalDateTime.now().toString(), chunkCount);
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}

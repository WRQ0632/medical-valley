package com.medicalvalley.server.ai;

import com.medicalvalley.server.ai.config.*;
import com.medicalvalley.server.ai.mapper.*;
import com.medicalvalley.server.ai.modules.*;
import com.medicalvalley.server.ai.service.*;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.rag.query.Query;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KnowledgeServiceTest {
    @TempDir Path directory;
    private KnowledgeDocumentMapper documents;
    private KnowledgeService service;
    private KnowledgeDocument publicDocument;
    private KnowledgeDocument internalDocument;
    private AiProperties properties;

    @BeforeEach void setup() {
        documents = mock(KnowledgeDocumentMapper.class);
        var notices = mock(AiKnowledgeMapper.class);
        when(notices.listPublishedNotices()).thenReturn(List.of());
        publicDocument = document(1, "public", "published");
        internalDocument = document(2, "internal", "published");
        when(documents.published()).thenReturn(List.of(publicDocument, internalDocument));
        when(documents.get(1)).thenReturn(publicDocument);
        when(documents.get(2)).thenReturn(internalDocument);
        when(documents.chunks(1)).thenReturn(List.of(new KnowledgeChunk(1, 1, 1, "公开条款", "公开制度正文")));
        when(documents.chunks(2)).thenReturn(List.of(new KnowledgeChunk(2, 2, 1, "内部条款", "内部制度正文")));
        EmbeddingModel embeddings = segments -> Response.from(segments.stream().map(s ->
            Embedding.from(s.text().startsWith("来源：") && !s.text().contains("《资料")
                ? new float[]{0, 1} : new float[]{1, 0})).toList());
        var factory = mock(AiChatModelFactory.class);
        when(factory.models()).thenReturn(new AiChatModelFactory.BuiltModels(
            new ModelConfigRow(1, "test", "local", "test", "chat", "embed", true, "", ""), null, embeddings));
        properties = new AiProperties();
        properties.setEnabled(true); // 下方 embedding 是进程内 stub，不访问外部模型。
        properties.setStoreFile(directory.resolve("store.json").toString());
        service = new KnowledgeService(factory, notices, documents, properties, new KnowledgeDocumentParser());
    }
    @AfterEach void cleanup() { service.destroy(); }

    @Test void enterpriseSearchNeverRetrievesInternalDocuments() {
        var contents = service.retriever("settlement").retrieve(Query.from("制度"));
        assertFalse(contents.isEmpty());
        assertTrue(contents.stream().allMatch(c -> "public".equals(c.textSegment().metadata().getString("visibility"))));
        assertTrue(contents.stream().noneMatch(c -> "2".equals(c.textSegment().metadata().getString("sourceId"))));
        assertTrue(service.retriever("park").retrieve(Query.from("制度")).stream()
            .anyMatch(c -> "internal".equals(c.textSegment().metadata().getString("visibility"))));
    }
    @Test void sourceLinkChecksLivePermissionsAndPublication() {
        assertThrows(SecurityException.class, () -> service.source("document", "2", "settlement"));
        assertEquals("资料2", service.source("document", "2", "park").title());
        when(documents.get(1)).thenReturn(document(1, "public", "disabled"));
        assertThrows(SecurityException.class, () -> service.source("document", "1", "park"));
        assertThrows(IllegalArgumentException.class, () -> service.source("builtin", "../application.yml", "park"));
    }
    @Test void contentChangesRebuildIndexWithoutRestart() {
        var retriever = service.retriever("settlement");
        retriever.retrieve(Query.from("制度"));
        when(documents.published()).thenReturn(List.of(internalDocument));
        when(documents.get(1)).thenReturn(document(1, "public", "disabled"));
        var updated = retriever.retrieve(Query.from("制度"));
        assertTrue(updated.stream().noneMatch(c -> "document".equals(c.textSegment().metadata().getString("kind"))));
    }
    @Test void citationsComeFromActualRetrievedMetadata() {
        var sources = service.sources(service.retriever("park").retrieve(Query.from("制度")));
        assertTrue(sources.stream().anyMatch(s -> s.id().equals("2") && s.title().equals("资料2") && s.location().equals("内部条款")));
    }
    @Test void mockModeMarksIndexStatusAsDisabled() throws Exception {
        properties.setMock(true);
        // mock 模式下 invalidate 后不再停留在「等待建立索引」，而是可区分的 disabled 状态
        service.invalidate();
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (!"disabled".equals(service.status().state()) && System.nanoTime() < deadline) Thread.sleep(5);
        assertEquals("disabled", service.status().state());
    }
    @Test void invalidationDuringBuildKeepsPendingInsteadOfFailed() throws Exception {
        // 构建期间发生新失效：按设计中断重排队，状态保持 pending（修复前会误报 failed）
        var firstEmbedEntered = new java.util.concurrent.CountDownLatch(1);
        var releaseFirstEmbed = new java.util.concurrent.CountDownLatch(1);
        var secondCollectEntered = new java.util.concurrent.CountDownLatch(1);
        var releaseSecondCollect = new java.util.concurrent.CountDownLatch(1);
        EmbeddingModel embeddings = segments -> {
            if (firstEmbedEntered.getCount() > 0) {
                firstEmbedEntered.countDown();
                try { releaseFirstEmbed.await(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
            }
            return Response.from(segments.stream().map(s -> Embedding.from(new float[]{1, 0})).toList());
        };
        var factory = mock(AiChatModelFactory.class);
        when(factory.models()).thenReturn(new AiChatModelFactory.BuiltModels(
            new ModelConfigRow(1, "test", "local", "test", "chat", "embed", true, "", ""), null, embeddings));
        var slowDocuments = mock(KnowledgeDocumentMapper.class);
        when(slowDocuments.published()).thenAnswer(invocation -> {
            // 第二次构建（重排队后）阻塞在收集阶段，以便观察第一次构建中断后的状态
            if (firstEmbedEntered.getCount() == 0 && secondCollectEntered.getCount() > 0) {
                secondCollectEntered.countDown();
                releaseSecondCollect.await();
            }
            return List.of(publicDocument);
        });
        when(slowDocuments.chunks(1)).thenReturn(List.of(new KnowledgeChunk(1, 1, 1, "公开条款", "公开制度正文")));
        var notices = mock(AiKnowledgeMapper.class);
        when(notices.listPublishedNotices()).thenReturn(List.of());
        var properties = new AiProperties();
        properties.setEnabled(true);
        properties.setStoreFile(directory.resolve("store-slow.json").toString());
        var slowService = new KnowledgeService(factory, notices, slowDocuments, properties, new KnowledgeDocumentParser());
        try {
            slowService.invalidate();
            assertTrue(firstEmbedEntered.await(2, java.util.concurrent.TimeUnit.SECONDS));
            slowService.invalidate(); // 构建期间再次失效
            releaseFirstEmbed.countDown(); // 第一次构建被打断
            assertTrue(secondCollectEntered.await(2, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("pending", slowService.status().state(), "被新失效打断时不应误报 failed");
            releaseSecondCollect.countDown();
            long deadline = System.nanoTime() + 2_000_000_000L;
            while (!"ready".equals(slowService.status().state()) && System.nanoTime() < deadline) Thread.sleep(5);
            assertEquals("ready", slowService.status().state());
        } finally { slowService.destroy(); }
    }
    private KnowledgeDocument document(long id, String visibility, String status) {
        return new KnowledgeDocument(id, "资料" + id, "制度", "1.0", visibility, status, "test.md", 10, 1, "", "");
    }
}

package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.mapper.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiExternalCallSafetyTest {
    @ParameterizedTest @ValueSource(booleans = {false, true})
    void disabledOrMockBlocksEveryExternalEntryBeforeReadingCredentials(boolean mock) throws Exception {
        var properties = new AiProperties();
        properties.setEnabled(mock);
        properties.setMock(mock);
        var configs = mock(AiModelConfigMapper.class);
        var client = mock(ModelCatalogClient.class);
        var models = mock(AiChatModelFactory.class);
        var knowledge = mock(KnowledgeService.class);
        var documents = mock(KnowledgeDocumentMapper.class);
        var notices = mock(AiKnowledgeMapper.class);

        assertNull(new AiChatModelFactory(configs, properties).models());
        // null 作为哨兵：开关必须在读取请求/数据库密钥/构建模型之前拒绝，不会进入任何 HTTP 客户端。
        var catalogError = assertThrows(IllegalArgumentException.class,
            () -> new ModelCatalogService(configs, client, properties).list(null));
        var testError = assertThrows(IllegalArgumentException.class,
            () -> new ModelConfigService(configs, models, knowledge, properties).test(null));
        assertTrue(catalogError.getMessage().contains("不能访问外部模型服务"));
        assertEquals(catalogError.getMessage(), testError.getMessage());
        var retriever = new KnowledgeService(models, notices, documents, properties, new KnowledgeDocumentParser());
        try {
            assertNull(retriever.retriever("park"));
            assertNull(retriever.retriever("settlement"));
            retriever.invalidate();
            long deadline = System.nanoTime() + 2_000_000_000L;
            while (!"disabled".equals(retriever.status().state()) && System.nanoTime() < deadline) Thread.sleep(5);
            assertEquals("disabled", retriever.status().state());
        } finally { retriever.destroy(); }
        verifyNoInteractions(configs, client, models, knowledge, documents, notices);
    }

    @Test void realAccessRequiresExplicitEnableAndNonMockMode() {
        var properties = new AiProperties();
        assertFalse(properties.isExternalCallsEnabled());
        properties.setEnabled(true);
        assertDoesNotThrow(properties::requireExternalCalls);
        properties.setMock(true);
        assertFalse(properties.isExternalCallsEnabled());
    }
}

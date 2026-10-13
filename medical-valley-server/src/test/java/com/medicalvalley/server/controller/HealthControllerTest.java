package com.medicalvalley.server.controller;

import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.service.KnowledgeService;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 健康检查的纯单元测试（Mockito，不依赖数据库与真实模型）。 */
class HealthControllerTest {

    private HealthController newController(ParkQueryMapper mapper, KnowledgeService knowledgeService) {
        AiProperties aiProperties = new AiProperties();
        aiProperties.setEnabled(true);
        aiProperties.setMock(true);
        return new HealthController(mapper, aiProperties, knowledgeService);
    }

    @Test void allComponentsHealthyReturnUp() {
        var mapper = mock(ParkQueryMapper.class);
        var knowledgeService = mock(KnowledgeService.class);
        when(knowledgeService.status()).thenReturn(new KnowledgeService.IndexStatus("ready", "索引已就绪", "", 10));
        var response = newController(mapper, knowledgeService).health();
        assertTrue(response.success());
        assertEquals("up", response.data().get("status"));
        assertEquals("up", response.data().get("db"));
        assertEquals("mock", response.data().get("ai"));
        var knowledgeIndex = (java.util.Map<?, ?>) response.data().get("knowledgeIndex");
        assertEquals("ready", knowledgeIndex.get("state"));
        assertEquals("索引已就绪", knowledgeIndex.get("message"));
    }

    @Test void dbFailureReturnsDegradedAndDownWithoutThrowing() {
        var mapper = mock(ParkQueryMapper.class);
        var knowledgeService = mock(KnowledgeService.class);
        when(mapper.ping()).thenThrow(new IllegalStateException("数据库不可用"));
        when(knowledgeService.status()).thenReturn(new KnowledgeService.IndexStatus("ready", "索引已就绪", "", 10));
        // DB 查询抛异常时不向外抛出，整体降级为 degraded 且 db=down
        var response = assertDoesNotThrow(() -> newController(mapper, knowledgeService).health());
        assertTrue(response.success());
        assertEquals("degraded", response.data().get("status"));
        assertEquals("down", response.data().get("db"));
    }

    @Test void knowledgeStatusFailureReturnsDegradedWithoutThrowing() {
        var mapper = mock(ParkQueryMapper.class);
        var knowledgeService = mock(KnowledgeService.class);
        when(knowledgeService.status()).thenThrow(new IllegalStateException("索引状态读取失败"));
        var response = assertDoesNotThrow(() -> newController(mapper, knowledgeService).health());
        assertEquals("degraded", response.data().get("status"));
        assertEquals("up", response.data().get("db"));
        assertNull(response.data().get("knowledgeIndex"));
    }
}

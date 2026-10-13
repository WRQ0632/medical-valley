package com.medicalvalley.server.ai;

import com.medicalvalley.server.ai.mapper.KnowledgeDocumentMapper;
import com.medicalvalley.server.ai.modules.*;
import com.medicalvalley.server.ai.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class KnowledgeDocumentServiceTest {
    @Test void uploadCreatesDraftAndRetainsOriginalFile() throws Exception {
        var mapper = mock(KnowledgeDocumentMapper.class);
        var index = mock(KnowledgeService.class);
        var service = new KnowledgeDocumentService(mapper, new KnowledgeDocumentParser(), index);
        when(mapper.insert(anyMap())).thenAnswer(invocation -> {
            Map<String, Object> row = invocation.getArgument(0);
            assertEquals("test.md", row.get("filename"));
            assertArrayEquals("# 办理流程\n资料内容".getBytes(java.nio.charset.StandardCharsets.UTF_8), (byte[]) row.get("originalFile"));
            row.put("id", 7L); return 1;
        });
        when(mapper.get(7)).thenReturn(new KnowledgeDocument(7, "流程", "制度", "1.0", "public", "draft", "test.md", 20, 1, "", ""));
        var file = new MockMultipartFile("file", "../test.md", "text/markdown", "# 办理流程\n资料内容".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals("draft", service.upload(file, new KnowledgeDocumentRequest("流程", "制度", "1.0", "public")).status());
        verify(mapper).insertChunk(eq(7L), eq(1), eq("办理流程"), contains("资料内容"));
        verifyNoInteractions(index);
    }
    @Test void publicationRetiresPreviousVersionAndInvalidatesAfterCommit() {
        var mapper = mock(KnowledgeDocumentMapper.class);
        var index = mock(KnowledgeService.class);
        var document = new KnowledgeDocument(7, "流程", "制度", "2.0", "public", "draft", "test.md", 20, 1, "", "");
        when(mapper.get(7)).thenReturn(document);
        var service = new KnowledgeDocumentService(mapper, new KnowledgeDocumentParser(), index);
        service.status(7, "published");
        var order = inOrder(mapper, index);
        order.verify(mapper).get(7);
        order.verify(mapper).retirePrevious(7, "流程", "public");
        order.verify(mapper).setStatus(7, "published");
        order.verify(index).invalidateAfterCommit();
    }
}

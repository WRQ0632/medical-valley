package com.medicalvalley.server.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.medicalvalley.server.ai.mapper.AiModelConfigMapper;
import com.medicalvalley.server.ai.modules.ModelCatalogRequest;
import com.medicalvalley.server.ai.modules.ModelConfigRow;
import org.junit.jupiter.api.Test;

class ModelCatalogServiceTest {
    private final AiModelConfigMapper mapper = mock(AiModelConfigMapper.class);
    private final ModelCatalogClient client = mock(ModelCatalogClient.class);
    private final ModelCatalogService service = new ModelCatalogService(mapper, client, enabledProperties());

    private static com.medicalvalley.server.ai.config.AiProperties enabledProperties() {
        var properties = new com.medicalvalley.server.ai.config.AiProperties();
        properties.setEnabled(true); // 客户端为 mock，仅测试目录凭据路由。
        return properties;
    }

    private void existing() {
        when(mapper.findById(7L)).thenReturn(new ModelConfigRow(7, "测试", "https://relay.example/v1/",
                "test-saved-key", "example-chat", null, false, null, null));
    }

    @Test void savedKeyOnlyGoesToTheOriginalBaseUrl() {
        existing();
        service.list(new ModelCatalogRequest(7L, "https://relay.example/v1", ""));
        verify(client).list("https://relay.example/v1", "test-saved-key");
    }

    @Test void changingHostOrPathNeverForwardsSavedKey() {
        existing();
        for (String base : new String[]{"https://other.example/v1", "https://relay.example/other"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.list(new ModelCatalogRequest(7L, base, "tes****key")));
        }
        verifyNoInteractions(client);
    }

    @Test void explicitKeyAllowsAnUnsavedCustomRelayWithoutDatabaseAccess() {
        service.list(new ModelCatalogRequest(null, "https://relay.example/v1", " test-new-key "));
        verify(client).list("https://relay.example/v1", "test-new-key");
        verifyNoInteractions(mapper);
    }

    @Test void missingConfigMissingKeyAndHeaderInjectionAreRejectedBeforeNetworking() {
        assertThrows(IllegalArgumentException.class, () -> service.list(new ModelCatalogRequest(null, "https://relay.example", "")));
        assertThrows(IllegalArgumentException.class, () -> service.list(new ModelCatalogRequest(123L, "https://relay.example", "")));
        assertThrows(IllegalArgumentException.class, () -> service.list(new ModelCatalogRequest(null, "https://relay.example", "bad\nkey")));
        assertThrows(IllegalArgumentException.class, () -> service.list(new ModelCatalogRequest(null, "https://relay.example", "bad密钥")));
        verifyNoInteractions(client);
    }
}

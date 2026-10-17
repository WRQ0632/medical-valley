package com.medicalvalley.server.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.controller.AiConfigController;
import com.medicalvalley.server.ai.modules.ModelCatalogRequest;
import com.medicalvalley.server.security.RequirePermission;
import java.net.InetAddress;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

class ModelCatalogClientTest {
    @Test void endpointPreservesCustomBasePathAndRejectsUnsafeUrlComponents() {
        assertEquals("https://relay.example/proxy/v1/models", ModelCatalogClient.modelsUri(" https://relay.example/proxy/v1/ ").toString());
        assertEquals("https://api.deepseek.com/models", ModelCatalogClient.modelsUri("https://api.deepseek.com").toString());
        for (String base : new String[]{"http://relay.example", "https://u:p@relay.example", "https://relay.example?k=secret",
                "https://relay.example/#secret", "https://relay.example/v1/models", "https://relay.example/v1/chat/completions"}) {
            assertThrows(IllegalArgumentException.class, () -> ModelCatalogClient.modelsUri(base));
        }
    }

    @Test void parseDeduplicatesAndDoesNotGuessUnspecifiedCapabilities() throws Exception {
        var client = new ModelCatalogClient(new ObjectMapper());
        var models = client.parse("""
            {"data":[{"id":"custom-chat"},{"id":"custom-chat"},{"id":"custom-embed","type":"embedding"},
                     {"id":"picture","type":"image"},{"id":""},{"id":23}]}
            """);
        assertEquals(3, models.size());
        assertEquals("unknown", models.get(0).kind());
        assertEquals("embedding", models.get(1).kind());
        assertEquals("other", models.get(2).kind());
        assertEquals("unknown", client.parse("{\"data\":[{\"id\":\"deepseek-current\"}]}").get(0).kind());
        assertThrows(IllegalArgumentException.class, () -> client.parse("{\"models\":[]}"));
    }

    @Test void privateTargetsAreRejectedBeforeAnyHttpRequest() throws Exception {
        var http = mock(HttpClient.class);
        for (byte[] ip : new byte[][]{{127, 0, 0, 1}, {10, 1, 2, 3}, {(byte)169, (byte)254, (byte)169, (byte)254},
                {100, 64, 0, 1}, {(byte)192, (byte)168, 0, 1}}) {
            var address = InetAddress.getByAddress(ip);
            var client = new ModelCatalogClient(new ObjectMapper(), http, host -> new InetAddress[]{address});
            assertThrows(IllegalArgumentException.class, () -> client.list("https://relay.example/v1", "test-key"));
        }
        verifyNoInteractions(http);
    }

    @SuppressWarnings("unchecked")
    @Test void mockedHttpUsesGetModelsAndNeverExposesUpstreamSecretsOrFollowsRedirects() throws Exception {
        var http = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        var address = InetAddress.getByAddress(new byte[]{8, 8, 8, 8});
        var client = new ModelCatalogClient(new ObjectMapper(), http, host -> new InetAddress[]{address});
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"data\":[{\"id\":\"a-model\"}]}");
        assertEquals("a-model", client.list("https://relay.example/v1", "test-only-key").get(0).id());
        verify(http).send(argThat(request -> request.method().equals("GET")
                && request.uri().getPath().equals("/v1/models")
                && request.headers().firstValue("Authorization").orElse("").equals("Bearer test-only-key")), any(HttpResponse.BodyHandler.class));
        when(response.statusCode()).thenReturn(302);
        when(response.body()).thenReturn("test-only-key should not be echoed");
        var error = assertThrows(IllegalArgumentException.class, () -> client.list("https://relay.example/v1", "test-only-key"));
        assertFalse(error.getMessage().contains("test-only-key"));
        when(response.statusCode()).thenReturn(401);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> client.list("https://relay.example/v1", "test-only-key")).getMessage().contains("密钥"));
    }

    @Test void modelDiscoveryRequiresTheSameSuperOnlyPermissionAsConfigChanges() throws Exception {
        assertEquals("admin:update", AiConfigController.class.getMethod("models", ModelCatalogRequest.class)
                .getAnnotation(RequirePermission.class).value());
    }
}

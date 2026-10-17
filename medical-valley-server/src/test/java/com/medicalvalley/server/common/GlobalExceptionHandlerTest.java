package com.medicalvalley.server.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.service.SettlementAccountDisabledException;
import org.junit.jupiter.api.Test;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void disabledSettlementAccountHasDedicatedErrorCode() throws Exception {
        ApiResponse<Void> response = handler.handleSettlementAccountDisabled(
            new SettlementAccountDisabledException()
        );

        assertFalse(response.success());
        assertEquals("SETTLEMENT_ACCOUNT_DISABLED", response.code());
        assertEquals("账号已被禁用，请重新登录", response.message());
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsBytes(response));
        assertEquals("SETTLEMENT_ACCOUNT_DISABLED", json.get("code").asText());
        assertTrue(json.has("data"));
        assertTrue(json.get("data").isNull());
    }

    @Test
    void ordinaryForbiddenResponseKeepsExistingShapeWithoutCode() throws Exception {
        ApiResponse<Void> response = handler.handleSecurity(new SecurityException("无权操作"));
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsBytes(response));

        assertEquals("无权操作", json.get("message").asText());
        assertTrue(json.has("data"));
        assertTrue(json.get("data").isNull());
        assertFalse(json.has("code"));
    }
}

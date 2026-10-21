package com.medicalvalley.server.ai;

import com.medicalvalley.server.ai.service.ChatSessionKey;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatSessionKeyTest {
    @Test void sameClientIdCannotShareHistoryAcrossUsersOrScopes() {
        String id = ChatSessionKey.externalId(null);
        String key = ChatSessionKey.memoryId("park", "1", id);
        assertEquals(64, key.length());
        assertEquals(key, ChatSessionKey.memoryId("park", "1", id));
        assertNotEquals(key, ChatSessionKey.memoryId("park", "2", id));
        assertNotEquals(key, ChatSessionKey.memoryId("settlement", "1", id));
    }
    @Test void rejectsMalformedIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> ChatSessionKey.externalId("other-user-chat"));
        assertThrows(IllegalArgumentException.class, () -> ChatSessionKey.externalId("1-1-1-1-1"));
        assertThrows(SecurityException.class, () -> ChatSessionKey.memoryId("park", "", "a"));
    }
}

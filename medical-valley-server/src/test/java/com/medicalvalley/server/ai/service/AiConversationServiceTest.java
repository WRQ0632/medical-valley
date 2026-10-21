package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.mapper.AiChatRecordMapper;
import com.medicalvalley.server.ai.mapper.AiConversationMapper;
import com.medicalvalley.server.modules.settlement.ApplyTaskItem;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.service.ApplyTaskService;
import com.medicalvalley.server.service.SettlementService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiConversationServiceTest {
    private final SettlementService settlement = mock(SettlementService.class);
    private final AiConversationMapper conversations = mock(AiConversationMapper.class);
    private final AiChatRecordMapper records = mock(AiChatRecordMapper.class);
    private final ChatRecordService chatRecords = mock(ChatRecordService.class);
    private final ApplyTaskService applyTasks = mock(ApplyTaskService.class);
    private final AiConversationService service = new AiConversationService(
        settlement, conversations, records, chatRecords, applyTasks, new ObjectMapper());
    private static final String SESSION = "0f0b8140-15b4-40cb-9e43-76138997acde";

    @BeforeEach void login() {
        when(settlement.getCurrentUser("token")).thenReturn(new SettlementAuthUser("acct", "测试企业", 42L));
    }

    @Test void listUsesAuthenticatedEnterpriseUserId() {
        service.list("token");
        verify(conversations).listRecent(42L);
        verifyNoInteractions(records);
    }

    @Test void cannotReadAnotherAccountsConversation() {
        when(conversations.find(SESSION)).thenReturn(new AiConversationMapper.Row(SESSION, 99L, "他人会话"));

        assertThrows(IllegalArgumentException.class, () -> service.entries("token", SESSION));
        verify(records, never()).listConversationEntries(anyLong(), anyString());
    }

    @Test void firstMessageCreatesAccountScopedIndexAndDurableEntry() {
        when(conversations.find(SESSION)).thenReturn(null);
        when(conversations.insert(eq(SESSION), eq(42L), anyString(), anyString())).thenReturn(1);

        service.recordMessage(SESSION, 42L, "测试联系人", "user", "  我想申请入驻园区  ");

        verify(conversations).insert(eq(SESSION), eq(42L), eq("我想申请入驻园区"), eq("我想申请入驻园区"));
        verify(chatRecords).saveConversationMessage(anyString(), eq(SESSION), eq(42L),
            eq("测试联系人"), eq("user"), eq("  我想申请入驻园区  "));
        verify(conversations).touch(eq(SESSION), eq(42L), eq("我想申请入驻园区"), eq("我想申请入驻园区"));
    }

    @Test void linkedTaskMustBelongToAuthenticatedAccount() {
        when(conversations.find(SESSION)).thenReturn(new AiConversationMapper.Row(SESSION, 42L, "申请入驻"));
        when(records.findConversationEvent(42L, SESSION, "event-1"))
            .thenReturn(new AiChatRecordMapper.EventRow("apply:create", "{}"));
        when(applyTasks.get("token", "task-1")).thenReturn(
            new ApplyTaskItem("task-1", "editing", 0, null, null, null, List.of()));
        when(records.updateConversationEvent(eq(42L), eq(SESSION), eq("event-1"), anyString())).thenReturn(1);

        service.linkApplyTask("token", SESSION, "event-1", "task-1");

        verify(applyTasks).get("token", "task-1");
        verify(records).updateConversationEvent(eq(42L), eq(SESSION), eq("event-1"), contains("task-1"));
    }
}

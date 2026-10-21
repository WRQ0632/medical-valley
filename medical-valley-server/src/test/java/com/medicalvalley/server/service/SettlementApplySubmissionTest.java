package com.medicalvalley.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.common.GlobalExceptionHandler;
import com.medicalvalley.server.controller.SettlementApplyController;
import com.medicalvalley.server.controller.SettlementApplyTaskController;
import com.medicalvalley.server.mapper.ApplyTaskMapper;
import com.medicalvalley.server.mapper.ParkQueryMapper;
import com.medicalvalley.server.modules.apply.ApplyItem;
import com.medicalvalley.server.modules.apply.ApplyUpsertRequest;
import com.medicalvalley.server.modules.settlement.*;
import com.medicalvalley.server.security.AuthInterceptor;
import com.medicalvalley.server.security.UserContext;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 两个真实提交入口共用实际服务，只有认证和持久化依赖使用 mock。 */
class SettlementApplySubmissionTest {
    private final ObjectMapper json = new ObjectMapper();
    private final ParkQueryMapper users = mock(ParkQueryMapper.class);
    private final SettlementAuthService auth = mock(SettlementAuthService.class);
    private final ApplyService applies = mock(ApplyService.class);
    private final ApplyTaskMapper tasks = mock(ApplyTaskMapper.class);
    private final SettlementService settlement = new SettlementService(users, auth, applies, null, null);
    private final ApplyTaskService taskService = new ApplyTaskService(settlement, users, tasks, json, new ApplyMaterialRecognition());
    private MockMvc mvc;

    @BeforeEach void setup() {
        when(auth.getCurrentUser("test")).thenReturn(new SettlementAuthUser("account", "账号企业", 1L));
        when(users.lockEnterpriseUser(1L)).thenReturn(new EnterpriseUserItem(1L, "account", "", "账号企业",
            null, "联系人", "13800000000", "pending", null, "", false));
        when(applies.createApplyForUser(any(), eq(1L))).thenReturn(new ApplyItem(42L, "SQ42", "企业", "人", "13800000000", "2026-10-19", "pending", null));
        mvc = MockMvcBuilders.standaloneSetup(new SettlementApplyController(settlement), new SettlementApplyTaskController(taskService))
            .addInterceptors(new AuthInterceptor(null, settlement, json))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @AfterEach void clearContext() { UserContext.clear(); }

    static Stream<SettlementApplyRequest> invalidRequests() {
        return Stream.of(
            new SettlementApplyRequest(null, "联系人", "13800000000", null, null, null, null),
            new SettlementApplyRequest("企业", "  ", "13800000000", null, null, null, null),
            new SettlementApplyRequest("企业", "联系人", "", null, null, null, null),
            new SettlementApplyRequest("企业", "联系人", "not-a-phone", null, null, null, null),
            new SettlementApplyRequest("企".repeat(129), "联系人", "13800000000", null, null, null, null),
            new SettlementApplyRequest("企业", "人".repeat(33), "13800000000", null, null, null, null),
            new SettlementApplyRequest("企业", "联系人", "13800000000", "业".repeat(65), null, null, null),
            new SettlementApplyRequest("企业", "联系人", "13800000000", null, "规".repeat(33), null, null),
            new SettlementApplyRequest("企业", "联系人", "13800000000", null, null, "址".repeat(256), null),
            new SettlementApplyRequest("企业", "联系人", "13800000000", null, null, null, "介".repeat(501))
        );
    }

    private ApplyTaskMapper.Row row(String state, int revision, SettlementApplyRequest payload) throws Exception {
        return new ApplyTaskMapper.Row("task", 1L, state, revision, json.writeValueAsString(payload),
            "submitted".equals(state) ? 42L : null, "submitted".equals(state) ? "SQ42" : null);
    }

    @ParameterizedTest @MethodSource("invalidRequests")
    void ordinaryAndTaskSubmissionRejectTheSameInvalidFields(SettlementApplyRequest payload) throws Exception {
        mvc.perform(post("/api/settlement/apply/submit").header("Authorization", "Bearer test")
                .contentType("application/json").content(json.writeValueAsString(payload)))
            .andExpect(status().isBadRequest());
        when(tasks.lock("task", 1L)).thenReturn(row("editing", 3, payload));
        mvc.perform(post("/api/settlement/apply/tasks/task/submit").header("Authorization", "Bearer test")
                .contentType("application/json").content("{\"expectedRevision\":3,\"confirmed\":true}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(applies);
        verify(users, never()).updateEnterpriseUserApply(anyLong(), anyString(), anyLong());
        verify(tasks, never()).attach(anyString(), anyLong(), anyLong());
        verify(tasks, never()).submitted(anyString(), anyLong(), anyString());
    }

    @Test void schemaBoundsAndWhitespaceAreHandledAtTheServiceBoundary() {
        var payload = new SettlementApplyRequest(" " + "企".repeat(128) + " ", " " + "人".repeat(32) + " ",
            " 13800000000 ", "业".repeat(64), "规".repeat(32), "址".repeat(255), "介".repeat(500));
        assertEquals(42L, settlement.submitApply("test", payload).applyId());
        var captured = ArgumentCaptor.forClass(ApplyUpsertRequest.class);
        verify(applies).createApplyForUser(captured.capture(), eq(1L));
        assertEquals(128, captured.getValue().name().length());
        assertEquals(32, captured.getValue().contact().length());
        assertEquals("13800000000", captured.getValue().phone());
        assertEquals(500, captured.getValue().description().length());
    }

    @Test void validTaskUsesTheSharedSubmissionAndKeepsOptionalFieldsOptional() throws Exception {
        var payload = new SettlementApplyRequest(" 企业 ", " 联系人 ", " 13800000000 ", " ", null, null, "  简介  ");
        when(tasks.lock("task", 1L)).thenReturn(row("editing", 3, payload), row("submitted", 4, payload));
        assertEquals(42L, taskService.submit("test", "task", new ApplyTaskItem.SubmitRequest(3, true)).applyId());
        var captured = ArgumentCaptor.forClass(ApplyUpsertRequest.class);
        verify(applies).createApplyForUser(captured.capture(), eq(1L));
        assertEquals("企业", captured.getValue().name());
        assertEquals("联系人", captured.getValue().contact());
        assertEquals("13800000000", captured.getValue().phone());
        assertNull(captured.getValue().industry());
        assertEquals("简介", captured.getValue().description());
        var order = inOrder(users, tasks, applies);
        order.verify(users).lockEnterpriseUser(1L);
        order.verify(tasks).lock("task", 1L);
        order.verify(users).lockEnterpriseUser(1L);
        order.verify(applies).createApplyForUser(any(), eq(1L));
        order.verify(tasks).attach("task", 42L, 1L);
        order.verify(tasks).submitted("task", 42L, "SQ42");
    }

    @Test void nullSubmissionIsRejectedBeforeCreatingAnApply() {
        assertThrows(IllegalArgumentException.class, () -> settlement.submitApply("test", null));
        verifyNoInteractions(applies);
    }

    @Test void aiGeneratedDraftStillMustPassTheFormalSubmissionRules() throws Exception {
        var holder = new com.medicalvalley.server.ai.tool.ApplyDraftHolder();
        var tool = new com.medicalvalley.server.ai.tool.ApplyTools(holder, payload -> {});
        tool.prepareApplyDraft("企".repeat(129), "联系人", "13800000000", "生物医药", "50人以下", "", "");
        assertNotNull(holder.get(), "本地工具起草不应被当作正式提交或模型调用");
        var payload = json.convertValue(holder.get(), SettlementApplyRequest.class);
        when(tasks.lock("task", 1L)).thenReturn(row("editing", 3, payload));
        assertThrows(IllegalArgumentException.class,
            () -> taskService.submit("test", "task", new ApplyTaskItem.SubmitRequest(3, true)));
        verifyNoInteractions(applies);
        verify(tasks, never()).attach(anyString(), anyLong(), anyLong());
    }

    @Test void incompleteDraftCanBeSavedButCannotBeSubmitted() throws Exception {
        var payload = new SettlementApplyRequest("", "", "", null, null, null, null);
        when(tasks.lock("task", 1L)).thenReturn(row("editing", 0, payload), row("editing", 1, payload));
        assertEquals("editing", taskService.save("test", "task", new ApplyTaskItem.SaveRequest(0, payload)).status());
        verify(tasks).save("task", json.writeValueAsString(payload));
        assertThrows(IllegalArgumentException.class,
            () -> taskService.submit("test", "task", new ApplyTaskItem.SubmitRequest(1, true)));
        verifyNoInteractions(applies);
    }

    @Test void submittedTaskRetriesDoNotRevalidateLegacyPayloadOrCreateAnotherApply() throws Exception {
        var incomplete = new SettlementApplyRequest("", "", "", null, null, null, null);
        when(tasks.lock("task", 1L)).thenReturn(row("submitted", 2, incomplete));
        assertEquals(42L, taskService.submit("test", "task", new ApplyTaskItem.SubmitRequest(0, true)).applyId());
        verifyNoInteractions(applies);
        verify(tasks, never()).attach(anyString(), anyLong(), anyLong());
    }
}

package com.medicalvalley.server.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.controller.AiChatController;
import com.medicalvalley.server.ai.controller.SettlementAiChatController;
import com.medicalvalley.server.ai.service.AiChatService;
import com.medicalvalley.server.common.RequestIdFilter;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.modules.settlement.SettlementAuthUser;
import com.medicalvalley.server.service.AuthService;
import com.medicalvalley.server.service.SettlementService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthInterceptorAsyncTest {
    @AfterEach void clearContext() { UserContext.clear(); }

    @RestController
    static class PublicController {
        @GetMapping("/public/operator")
        public String operator() { return UserContext.getCurrentUser() == null ? "anonymous" : "stale-user"; }
    }

    private void checkStream(String scope) throws Exception {
        var auth = mock(AuthService.class);
        var settlement = mock(SettlementService.class);
        var ai = mock(AiChatService.class);
        var stream = new SseEmitter(1000L);
        when(auth.requireCurrentUser("test")).thenReturn(new AuthUser("管理员", "super", 9L));
        when(settlement.getCurrentUser("test")).thenReturn(new SettlementAuthUser("enterprise", "企业", 7L));
        when(ai.chatPark(any(), any())).thenReturn(stream);
        when(ai.chatSettlement(anyString(), anyString(), any())).thenReturn(stream);
        String path = "park".equals(scope) ? "/api/ai/chat" : "/api/settlement/ai/chat";
        MockMvc mvc = MockMvcBuilders.standaloneSetup(
                new AiChatController(ai), new SettlementAiChatController(ai), new PublicController())
            .addFilters(new RequestIdFilter())
            .addMappedInterceptors(new String[]{"/api/**"}, new AuthInterceptor(auth, settlement, new ObjectMapper()))
            .build();
        // 复用一个请求线程：SSE 尚未完成时，该线程已经可以接收下一个公开请求。
        // SSE 的完成由另一个线程发起，不能依赖最终异步分派替原线程清理 ThreadLocal。
        try (var worker = Executors.newSingleThreadExecutor()) {
            var pending = worker.submit(() -> {
                try {
                    var result = mvc.perform(post(path).header("Authorization", "Bearer test")
                            .contentType("application/json").content("{\"message\":\"test\"}"))
                        .andExpect(request().asyncStarted()).andReturn();
                    assertNull(UserContext.getCurrentUser(), "SSE 初始分派必须释放原线程身份");
                    mvc.perform(get("/public/operator")).andExpect(content().string("anonymous"));
                    return result;
                } finally { UserContext.clear(); }
            }).get(5, TimeUnit.SECONDS);
            stream.complete();
            worker.submit(() -> {
                try {
                    mvc.perform(asyncDispatch(pending)).andExpect(status().isOk());
                    assertNull(UserContext.getCurrentUser(), "最终异步分派也必须清理身份");
                    return null;
                } finally { UserContext.clear(); }
            }).get(5, TimeUnit.SECONDS);
        } finally { stream.complete(); }
    }

    @Test void parkSseDoesNotLeakIntoReusedThread() throws Exception { checkStream("park"); }
    @Test void settlementSseDoesNotLeakIntoReusedThread() throws Exception { checkStream("settlement"); }

    @Test void synchronousRequestStillClearsItsUser() throws Exception {
        var auth = mock(AuthService.class);
        when(auth.requireCurrentUser("test")).thenReturn(new AuthUser("管理员", "super", 9L));
        MockMvcBuilders.standaloneSetup(new PublicController())
            .addInterceptors(new AuthInterceptor(auth, null, new ObjectMapper())).build()
            .perform(get("/public/operator").header("Authorization", "Bearer test"))
            .andExpect(content().string("stale-user"));
        assertNull(UserContext.getCurrentUser());
    }
}

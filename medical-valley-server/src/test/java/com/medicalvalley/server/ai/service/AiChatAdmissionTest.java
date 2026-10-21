package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.config.*;
import com.medicalvalley.server.ai.modules.ChatRequest;
import com.medicalvalley.server.modules.auth.AuthUser;
import com.medicalvalley.server.service.SettlementService;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiChatAdmissionTest {
    private AiProperties enabledProperties() {
        var properties = new AiProperties();
        properties.setEnabled(true); // 本类使用 mock/stub，不访问真实模型。
        return properties;
    }
    private AiChatService service(AiProperties config,AiChatModelFactory models,ChatRecordService records,AiAdmissionLimiter limiter,AiTrafficProperties traffic) {
        return new AiChatService(config,models,mock(KnowledgeService.class),records,mock(AiConversationService.class),new AiChatMemoryStore(records),mock(SettlementService.class),mock(com.medicalvalley.server.service.ApplyTaskService.class),
            mock(com.medicalvalley.server.service.DashboardService.class),mock(com.medicalvalley.server.service.ContractService.class),
            mock(com.medicalvalley.server.service.RepairService.class),mock(com.medicalvalley.server.service.FeedbackService.class),
            mock(com.medicalvalley.server.service.EnterpriseService.class),new ObjectMapper(),limiter,traffic);
    }
    @Test void disabledOrUnconfiguredServiceDoesNotLeakConcurrency() {
        var traffic=new AiTrafficProperties();var limiter=new AiAdmissionLimiter(traffic,()->0L);
        var config=enabledProperties();config.setEnabled(false);
        var service=service(config,mock(AiChatModelFactory.class),mock(ChatRecordService.class),limiter,traffic);
        try {
            service.chatPark(new AuthUser("测试","park",1L),new ChatRequest(null,"测试"));assertEquals(0,limiter.activeRequests());
            config.setEnabled(true);
            service.chatPark(new AuthUser("测试","park",1L),new ChatRequest(null,"测试"));assertEquals(0,limiter.activeRequests());
        } finally {service.destroy();}
    }
    @Test void startupFailureReleasesLeaseAndInvalidSessionDoesNotConsumeAdmission() {
        var traffic=new AiTrafficProperties();var limiter=new AiAdmissionLimiter(traffic,()->0L);
        var models=mock(AiChatModelFactory.class);when(models.models()).thenThrow(new IllegalStateException("测试配置失败"));
        var service=service(enabledProperties(),models,mock(ChatRecordService.class),limiter,traffic);
        try {
            assertThrows(IllegalArgumentException.class,()->service.chatPark(new AuthUser("测试","park",1L),new ChatRequest("invalid","测试")));
            assertEquals(0,limiter.trackedAccounts());
            service.chatPark(new AuthUser("测试","park",1L),new ChatRequest(null,"测试"));assertEquals(0,limiter.activeRequests());
        } finally {service.destroy();}
    }
    @Test void mockRecordFailureReleasesLeaseFromWorker() throws Exception {
        var traffic=new AiTrafficProperties();var limiter=new AiAdmissionLimiter(traffic,()->0L);
        var config=enabledProperties();config.setMock(true);
        var records=mock(ChatRecordService.class);
        doThrow(new IllegalStateException("测试数据库失败")).when(records).save(anyString(),anyString(),anyString(),anyString(),anyString());
        var service=service(config,mock(AiChatModelFactory.class),records,limiter,traffic);
        try {
            service.chatPark(new AuthUser("测试","park",1L),new ChatRequest(null,"测试"));
            verify(records,timeout(2000)).save(anyString(),anyString(),anyString(),anyString(),anyString());
            long deadline=System.nanoTime()+2_000_000_000L;
            while(limiter.activeRequests()!=0 && System.nanoTime()<deadline)Thread.sleep(5);
            assertEquals(0,limiter.activeRequests());
        } finally {service.destroy();}
    }
    @Test void validTimeoutOrderWarnsAfterStreamClosesAndKeepsLeaseUntilLateCompletion() throws Exception {
        try (var fixture = new PendingProvider()) {
            var result = fixture.startHttp();
            result.getAsyncResult(3000);
            assertTrue(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("AI 请求超时"));
            assertTrue(fixture.alarm.await(3, java.util.concurrent.TimeUnit.SECONDS), "连接关闭后仍须检查后台工作");
            assertEquals(1, fixture.limiter.activeRequests());
            assertThrows(AiTrafficRejectedException.class, () -> fixture.start());
            var firstHandler = fixture.handler.get();
            firstHandler.onCompleteResponse(dev.langchain4j.model.chat.response.ChatResponse.builder()
                .aiMessage(dev.langchain4j.data.message.AiMessage.from("迟到答复")).build());
            assertEquals(0, fixture.limiter.activeRequests());
            verify(fixture.records).save(anyString(), eq("park"), anyString(), eq("assistant"), eq("迟到答复"));
            fixture.start();
            assertEquals(1, fixture.limiter.activeRequests());
            // 旧请求的重复终止通知不能释放新请求的名额。
            firstHandler.onError(new IllegalStateException("旧请求重复回调"));
            assertEquals(1, fixture.limiter.activeRequests());
            fixture.handler.get().onError(new IllegalStateException("新请求实际结束"));
            assertEquals(0, fixture.limiter.activeRequests());
        }
    }

    @Test void clientDisconnectStillWarnsAndKeepsLeaseUntilProviderError() throws Exception {
        try (var fixture = new PendingProvider()) {
            var result = fixture.startHttp();
            var context = (org.springframework.mock.web.MockAsyncContext) result.getRequest().getAsyncContext();
            for (var listener : context.getListeners()) {
                listener.onError(new jakarta.servlet.AsyncEvent(context, new java.io.IOException("模拟客户端断开")));
            }
            assertTrue(fixture.alarm.await(3, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(1, fixture.limiter.activeRequests());
            assertThrows(AiTrafficRejectedException.class, () -> fixture.start());
            fixture.handler.get().onError(new IllegalStateException("断开后模型实际结束"));
            assertEquals(0, fixture.limiter.activeRequests());
        }
    }

    @Test void completedWorkCancelsAlarmAndDoesNotReleaseAnotherRequestsLease() throws Exception {
        try (var fixture = new PendingProvider()) {
            fixture.start();
            fixture.handler.get().onError(new IllegalStateException("及时结束"));
            assertEquals(0, fixture.limiter.activeRequests());
            assertFalse(fixture.alarm.await(1300, java.util.concurrent.TimeUnit.MILLISECONDS));
            fixture.start();
            assertEquals(1, fixture.limiter.activeRequests());
            fixture.handler.get().onError(new IllegalStateException("下一次请求结束"));
            assertEquals(0, fixture.limiter.activeRequests());
        }
    }

    private final class PendingProvider implements AutoCloseable {
        final AiTrafficProperties traffic = new AiTrafficProperties();
        final AiAdmissionLimiter limiter = new AiAdmissionLimiter(traffic, () -> 0L);
        final ChatRecordService records = mock(ChatRecordService.class);
        final AuthUser user = new AuthUser("测试", "park", 1L);
        final java.util.concurrent.CountDownLatch alarm = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicReference<dev.langchain4j.model.chat.response.StreamingChatResponseHandler> handler =
            new java.util.concurrent.atomic.AtomicReference<>();
        final ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(AiSseSender.class);
        final ch.qos.logback.core.AppenderBase<ch.qos.logback.classic.spi.ILoggingEvent> appender =
            new ch.qos.logback.core.AppenderBase<>() {
                @Override protected void append(ch.qos.logback.classic.spi.ILoggingEvent event) {
                    if (event.getFormattedMessage().contains("AI 后台工作超过告警阈值")) alarm.countDown();
                }
            };
        final AiChatService chatService;
        PendingProvider() {
            var config = enabledProperties();
            config.setEmitterTimeoutMs(500);
            config.setHardRequestTimeoutMs(1000);
            try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
                assertTrue(factory.getValidator().validate(config).isEmpty(), "测试必须使用可启动的配置");
            }
            var model = new dev.langchain4j.model.chat.StreamingChatModel() {
                @Override public void doChat(dev.langchain4j.model.chat.request.ChatRequest request,
                        dev.langchain4j.model.chat.response.StreamingChatResponseHandler responseHandler) { handler.set(responseHandler); }
            };
            var models = mock(AiChatModelFactory.class);
            when(models.models()).thenReturn(new AiChatModelFactory.BuiltModels(
                new com.medicalvalley.server.ai.modules.ModelConfigRow(1,"本地测试","local","test","test",null,true,"",""), model, null));
            chatService = service(config, models, records, limiter, traffic);
            appender.start(); logger.addAppender(appender);
        }
        void start() { chatService.chatPark(user, new ChatRequest(null, "本地测试")); }
        org.springframework.test.web.servlet.MvcResult startHttp() throws Exception {
            com.medicalvalley.server.security.UserContext.setCurrentUser(user);
            try {
                var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                    new com.medicalvalley.server.ai.controller.AiChatController(chatService))
                    .setMessageConverters(new org.springframework.http.converter.StringHttpMessageConverter(java.nio.charset.StandardCharsets.UTF_8),
                        new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter()).build();
                return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/ai/chat")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"message\":\"测试\"}")).andReturn();
            } finally { com.medicalvalley.server.security.UserContext.clear(); }
        }
        @Override public void close() {
            if (handler.get() != null && limiter.activeRequests() > 0) handler.get().onError(new IllegalStateException("测试清理"));
            chatService.destroy(); logger.detachAppender(appender); appender.stop();
        }
    }
    @Test void providerErrorAndCompletionStorageFailureReleaseConcurrency() {
        var traffic=new AiTrafficProperties();var limiter=new AiAdmissionLimiter(traffic,()->0L);
        var handler=new java.util.concurrent.atomic.AtomicReference<dev.langchain4j.model.chat.response.StreamingChatResponseHandler>();
        var model=new dev.langchain4j.model.chat.StreamingChatModel() {
            @Override public void doChat(dev.langchain4j.model.chat.request.ChatRequest request,
                    dev.langchain4j.model.chat.response.StreamingChatResponseHandler responseHandler) { handler.set(responseHandler); }
        };
        var models=mock(AiChatModelFactory.class);
        when(models.models()).thenReturn(new AiChatModelFactory.BuiltModels(
            new com.medicalvalley.server.ai.modules.ModelConfigRow(1,"本地测试","local","test","test",null,true,"",""),model,null));
        var records=mock(ChatRecordService.class);
        var service=service(enabledProperties(),models,records,limiter,traffic);
        var user=new AuthUser("测试","park",1L);
        try {
            service.chatPark(user,new ChatRequest(null,"测试"));
            assertEquals(1,limiter.activeRequests());
            assertThrows(AiTrafficRejectedException.class,()->service.chatPark(user,new ChatRequest(null,"重复测试")));
            handler.get().onError(new IllegalStateException("本地模型失败"));
            assertEquals(0,limiter.activeRequests());
            doThrow(new IllegalStateException("保存失败")).when(records).save(anyString(),anyString(),anyString(),eq("assistant"),anyString());
            service.chatPark(user,new ChatRequest(null,"再次测试"));
            assertEquals(1,limiter.activeRequests());
            handler.get().onCompleteResponse(dev.langchain4j.model.chat.response.ChatResponse.builder()
                .aiMessage(dev.langchain4j.data.message.AiMessage.from("测试答复")).build());
            assertEquals(0,limiter.activeRequests());
        } finally {service.destroy();}
    }

    @Test void deadlineEndsClientStreamButKeepsRunningProviderConcurrency() throws Exception {
        var traffic=new AiTrafficProperties();var limiter=new AiAdmissionLimiter(traffic,()->0L);
        var config=enabledProperties();config.setEmitterTimeoutMs(500);
        var handler=new java.util.concurrent.atomic.AtomicReference<dev.langchain4j.model.chat.response.StreamingChatResponseHandler>();
        var model=new dev.langchain4j.model.chat.StreamingChatModel() {
            @Override public void doChat(dev.langchain4j.model.chat.request.ChatRequest request,
                    dev.langchain4j.model.chat.response.StreamingChatResponseHandler responseHandler) { handler.set(responseHandler); }
        };
        var models=mock(AiChatModelFactory.class);
        when(models.models()).thenReturn(new AiChatModelFactory.BuiltModels(
            new com.medicalvalley.server.ai.modules.ModelConfigRow(1,"本地测试","local","test","test",null,true,"",""),model,null));
        var service=service(config,models,mock(ChatRecordService.class),limiter,traffic);
        var user=new AuthUser("测试","park",1L);
        com.medicalvalley.server.security.UserContext.setCurrentUser(user);
        try {
            var mvc=org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new com.medicalvalley.server.ai.controller.AiChatController(service))
                .setMessageConverters(new org.springframework.http.converter.StringHttpMessageConverter(java.nio.charset.StandardCharsets.UTF_8),
                    new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter()).build();
            var result=mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/ai/chat")
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"message\":\"测试\"}")).andReturn();
            result.getAsyncResult(3000);
            assertTrue(new String(result.getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8).contains("AI 请求超时"));
            assertNotNull(handler.get());
            assertEquals(1,limiter.activeRequests());
            assertThrows(AiTrafficRejectedException.class,()->service.chatPark(user,new ChatRequest(null,"超时后重试")));
            handler.get().onError(new IllegalStateException("本地调用实际结束"));
            assertEquals(0,limiter.activeRequests());
        } finally {com.medicalvalley.server.security.UserContext.clear();service.destroy();}
    }

}

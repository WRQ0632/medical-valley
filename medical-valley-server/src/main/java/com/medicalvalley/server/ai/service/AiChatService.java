package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.modules.ChatRequest;
import com.medicalvalley.server.ai.tool.ApplyDraftHolder;
import com.medicalvalley.server.ai.tool.ApplyTools;
import com.medicalvalley.server.ai.tool.ParkStatsTools;
import com.medicalvalley.server.ai.tool.RepairDraftHolder;
import com.medicalvalley.server.ai.tool.RepairTools;
import com.medicalvalley.server.ai.tool.SettlementTools;
import com.medicalvalley.server.service.ContractService;
import com.medicalvalley.server.service.DashboardService;
import com.medicalvalley.server.service.EnterpriseService;
import com.medicalvalley.server.service.FeedbackService;
import com.medicalvalley.server.service.RepairService;
import com.medicalvalley.server.service.SettlementService;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.TokenStream;
import java.util.Map;
import com.medicalvalley.server.modules.auth.AuthUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * AI 聊天流式编排服务。
 * SSE 选型：项目为 Spring MVC（非 WebFlux），用 SseEmitter 走 servlet 异步，无需引入额外响应式栈；
 * 认证拦截器在请求线程完成，UserContext 是 ThreadLocal，故当前用户/凭证在 Controller 请求线程取出后传入。
 * 流式基于 LangChain4j AiServices（TokenStream + @Tool + ContentRetriever）。
 */
@Service
public class AiChatService implements org.springframework.beans.factory.DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);

    /** 多轮记忆窗口大小（条） */
    private static final int MEMORY_MAX_MESSAGES = 10;

    private final AiProperties properties;
    private final AiChatModelFactory modelFactory;
    private final KnowledgeService knowledgeService;
    private final ChatRecordService chatRecordService;
    private final AiConversationService conversationService;
    private final AiChatMemoryStore memoryStore;
    private final SettlementService settlementService;
    private final com.medicalvalley.server.service.ApplyTaskService applyTaskService;
    private final DashboardService dashboardService;
    private final ContractService contractService;
    private final RepairService repairService;
    private final FeedbackService feedbackService;
    private final EnterpriseService enterpriseService;
    private final ObjectMapper objectMapper;
    private final AiAdmissionLimiter admission;
    private final AiMockChatService mockChatService;
    private final java.util.concurrent.ScheduledThreadPoolExecutor deadlines = new java.util.concurrent.ScheduledThreadPoolExecutor(1, runnable -> {
        Thread thread = new Thread(runnable, "ai-deadline");
        thread.setDaemon(true);
        return thread;
    });

    public AiChatService(
            AiProperties properties,
            AiChatModelFactory modelFactory,
            KnowledgeService knowledgeService,
            ChatRecordService chatRecordService,
            AiConversationService conversationService,
            AiChatMemoryStore memoryStore,
            SettlementService settlementService,
            com.medicalvalley.server.service.ApplyTaskService applyTaskService,
            DashboardService dashboardService,
            ContractService contractService,
            RepairService repairService,
            FeedbackService feedbackService,
            EnterpriseService enterpriseService,
            ObjectMapper objectMapper,
            AiAdmissionLimiter admission,
            com.medicalvalley.server.ai.config.AiTrafficProperties traffic) {
        this.properties = properties;
        this.modelFactory = modelFactory;
        this.knowledgeService = knowledgeService;
        this.chatRecordService = chatRecordService;
        this.conversationService = conversationService;
        this.memoryStore = memoryStore;
        this.settlementService = settlementService;
        this.applyTaskService = applyTaskService;
        this.dashboardService = dashboardService;
        this.contractService = contractService;
        this.repairService = repairService;
        this.feedbackService = feedbackService;
        this.enterpriseService = enterpriseService;
        this.objectMapper = objectMapper;
        this.admission = admission;
        this.mockChatService = new AiMockChatService(chatRecordService, conversationService, traffic);
        deadlines.setRemoveOnCancelPolicy(true);
    }

    /**
     * 管理端聊天（园区运营助手，RAG）。
     * @param userName 当前管理员名称（请求线程取出）
     * @param request 聊天请求
     * @return SSE 发射器
     */
    public SseEmitter chatPark(AuthUser user, ChatRequest request) {
        if (user.passwordChangeRequired()) throw new com.medicalvalley.server.security.PasswordChangeRequiredException();
        if (user.userId() == null) throw new SecurityException("请重新登录");
        return doChat("park", user.name(), String.valueOf(user.userId()), null, request, user);
    }

    /**
     * 企业端聊天（园区客服，RAG + 本企业数据工具）。
     * @param token 企业端登录凭证（请求线程取出，工具调用用）
     * @param enterpriseName 企业名称
     * @param request 聊天请求
     * @return SSE 发射器
     */
    public SseEmitter chatSettlement(String token, String enterpriseName, ChatRequest request) {
        var user = settlementService.getCurrentUser(token);
        if (user.passwordChangeRequired()) throw new com.medicalvalley.server.security.PasswordChangeRequiredException();
        return doChat("settlement", enterpriseName, String.valueOf(user.enterpriseUserId()), token, request, null);
    }

    private SseEmitter doChat(String userType, String userName, String ownerId, String token, ChatRequest request, AuthUser parkUser) {
        String sessionId = ChatSessionKey.externalId(request.sessionId());
        String memoryId = ChatSessionKey.memoryId(userType, ownerId, sessionId);
        var lease = admission.acquire(userType, ownerId, memoryId);
        SseEmitter emitter;
        AiSseSender sender;
        try {
            emitter = new SseEmitter(properties.getEmitterTimeoutMs() + 1000L);
            sender = new AiSseSender(emitter, lease, objectMapper, deadlines, properties);
        } catch (Throwable e) { lease.close(); throw e; }

        try {
            if (!properties.isEnabled()) {
                sender.sendError("AI 功能未启用");
                sender.complete();
                return emitter;
            }

            if (properties.isMock()) {
                mockChatService.run(sender, sessionId, memoryId, userType, userName, ownerId, request.message());
                return emitter;
            }

            AiChatModelFactory.BuiltModels models = modelFactory.models();
            if (models == null) {
                sender.sendError("未配置模型，请先在 AI 设置中配置");
                sender.complete();
                return emitter;
            }

            ContentRetriever retriever = knowledgeService.retriever(userType);
            var pendingConfirms = new java.util.concurrent.CopyOnWriteArrayList<PendingConfirm>();

            TokenStream stream = "settlement".equals(userType)
                ? buildSettlementStream(models, retriever, token, memoryId, request.message(), pendingConfirms::add)
                : buildParkStream(models, retriever, memoryId, request.message(), parkUser);

            if (!sender.isAlive()) { sender.complete(); return emitter; }
            // 先加载历史，再落本轮消息，避免首次回放把当前消息重复注入。
            if ("settlement".equals(userType)) {
                conversationService.recordMessage(sessionId, Long.parseLong(ownerId), userName, "user", request.message());
            } else {
                chatRecordService.save(memoryId, userType, userName, "user", request.message());
            }

            StringBuilder partial = new StringBuilder();
            stream
                .onRetrieved(contents -> sender.sendSources(knowledgeService.sources(contents)))
                .onPartialResponse(delta -> {
                    partial.append(delta);
                    sender.sendDelta(delta);
                })
                .onCompleteResponse(response -> {
                    try {
                        String answer = response.aiMessage() != null && response.aiMessage().text() != null
                            ? response.aiMessage().text()
                            : partial.toString();
                        if ("settlement".equals(userType)) {
                            conversationService.recordMessage(sessionId, Long.parseLong(ownerId), userName, "assistant", answer);
                            for (PendingConfirm confirm : pendingConfirms) {
                                String eventId = conversationService.recordEvent(sessionId, Long.parseLong(ownerId),
                                    userName, confirm.action(), confirm.payload());
                                sender.sendConfirm(confirm.action(), confirm.payload(), eventId);
                            }
                        } else {
                            chatRecordService.save(memoryId, userType, userName, "assistant", answer);
                        }
                        sender.sendDone(sessionId);
                    } catch (RuntimeException e) {
                        log.warn("AI 回复保存失败", e);
                        sender.sendError("回复保存失败，请稍后重试");
                    } finally { sender.complete(); }
                })
                .onError(error -> {
                    log.error("AI 流式调用失败: {}", error.getMessage());
                    sender.sendError("AI 服务调用失败，请稍后重试");
                    sender.complete();
                })
                .start();
            return emitter;
        } catch (RuntimeException e) {
            log.warn("AI 请求启动失败", e);
            sender.sendError("AI 服务暂不可用，请稍后重试");
            sender.complete();
            return emitter;
        } catch (Throwable e) {
            // Error 同样必须归还准入名额（complete 内含 lease.close，CAS 幂等）
            sender.complete();
            throw e;
        }
    }

    private TokenStream buildParkStream(
            AiChatModelFactory.BuiltModels models, ContentRetriever retriever,
            String sessionId, String message, AuthUser user) {
        // 统计工具按请求实例化：工具执行在模型回调线程取不到 UserContext，
        // 故在请求线程捕获 AuthUser 传入，供工具内做 *:view 权限检查（工具本身无状态、只读）
        ParkStatsTools statsTools = new ParkStatsTools(
            dashboardService, contractService, repairService, feedbackService, enterpriseService, user);
        AiServices<ParkAssistant> builder = AiServices.builder(ParkAssistant.class)
            .streamingChatModel(models.chatModel())
            .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(MEMORY_MAX_MESSAGES)
                .chatMemoryStore(memoryStore)
                .build())
            .tools(statsTools);
        if (retriever != null) {
            builder.contentRetriever(retriever);
        }
        return builder.build().chat(sessionId, message);
    }

    private TokenStream buildSettlementStream(
            AiChatModelFactory.BuiltModels models, ContentRetriever retriever,
            String token, String sessionId, String message, java.util.function.Consumer<PendingConfirm> confirmSink) {
        // 报修起草工具：payload 写 holder 后立刻通过回调发射 confirm 事件；
        // 回调执行在 LangChain4j 回调线程，AiSseSender 内部已做同步与断开保护
        RepairTools repairTools = new RepairTools(
            new RepairDraftHolder(),
            payload -> confirmSink.accept(new PendingConfirm("repair:create", payload))
        );
        // 入驻申请起草工具：与报修起草工具相同的回调线程与安全发布约定
        ApplyTools applyTools = new ApplyTools(
            new ApplyDraftHolder(),
            payload -> confirmSink.accept(new PendingConfirm("apply:create", payload))
        );
        AiServices<SettlementAssistant> builder = AiServices.builder(SettlementAssistant.class)
            .streamingChatModel(models.chatModel())
            .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(MEMORY_MAX_MESSAGES)
                .chatMemoryStore(memoryStore)
                .build())
            .tools(new SettlementTools(settlementService, token), new com.medicalvalley.server.ai.tool.ApplyTaskTools(applyTaskService, token), repairTools, applyTools);
        if (retriever != null) {
            builder.contentRetriever(retriever);
        }
        return builder.build().chat(sessionId, message);
    }

    private record PendingConfirm(String action, Map<String, Object> payload) {}

    @Override public void destroy() { deadlines.shutdownNow(); mockChatService.shutdownNow(); }
}

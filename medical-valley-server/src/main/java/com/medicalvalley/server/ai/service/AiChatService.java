package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.config.AiChatModelFactory;
import com.medicalvalley.server.ai.config.AiProperties;
import com.medicalvalley.server.ai.modules.ChatRequest;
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
import java.util.LinkedHashMap;
import java.util.Map;
import com.medicalvalley.server.modules.auth.AuthUser;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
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

    /** mock 模式的固定回复文案（无模型 Key 环境供前端流式联调） */
    private static final String MOCK_REPLY =
        "您好，我是园区智能助手（当前为演示模式，未连接真实大模型）。"
        + "我可以帮您查询入驻申请进度、合同信息和报修工单状态，"
        + "也可以解答入驻流程、收费标准、报修指引等常见问题。"
        + "在 AI 设置中配置真实模型后，这些能力将由大模型驱动。"
        + "本条回复为 mock 数据，仅用于前端流式输出联调。";

    /** mock 模式逐字输出间隔（毫秒） */
    private static final long MOCK_DELTA_INTERVAL_MS = 20;

    /** mock 模式识别报修诉求的关键词 */
    private static final String[] MOCK_REPAIR_KEYWORDS = {"报修", "漏水", "坏了", "维修", "故障"};

    /** mock 模式报修场景的回复文案 */
    private static final String MOCK_REPAIR_REPLY =
        "收到您的报修诉求（当前为演示模式，未连接真实大模型）。"
        + "已根据您的描述生成待确认报修表单，请核对类型、内容、联系人与电话后确认提交。"
        + "本条回复及表单为 mock 数据，仅用于前端联调。";

    private final AiProperties properties;
    private final AiChatModelFactory modelFactory;
    private final KnowledgeService knowledgeService;
    private final ChatRecordService chatRecordService;
    private final AiChatMemoryStore memoryStore;
    private final SettlementService settlementService;
    private final DashboardService dashboardService;
    private final ContractService contractService;
    private final RepairService repairService;
    private final FeedbackService feedbackService;
    private final EnterpriseService enterpriseService;
    private final ObjectMapper objectMapper;
    private final AiAdmissionLimiter admission;
    private final ExecutorService mockExecutor;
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
            AiChatMemoryStore memoryStore,
            SettlementService settlementService,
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
        this.memoryStore = memoryStore;
        this.settlementService = settlementService;
        this.dashboardService = dashboardService;
        this.contractService = contractService;
        this.repairService = repairService;
        this.feedbackService = feedbackService;
        this.enterpriseService = enterpriseService;
        this.objectMapper = objectMapper;
        this.admission = admission;
        deadlines.setRemoveOnCancelPolicy(true);
        this.mockExecutor = Executors.newFixedThreadPool(traffic.getGlobalConcurrency(), runnable -> {
            Thread thread = new Thread(runnable, "ai-mock-stream");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * 管理端聊天（园区运营助手，RAG）。
     * @param userName 当前管理员名称（请求线程取出）
     * @param request 聊天请求
     * @return SSE 发射器
     */
    public SseEmitter chatPark(AuthUser user, ChatRequest request) {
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
        return doChat("settlement", enterpriseName, String.valueOf(user.enterpriseUserId()), token, request, null);
    }

    private SseEmitter doChat(String userType, String userName, String ownerId, String token, ChatRequest request, AuthUser parkUser) {
        String sessionId = ChatSessionKey.externalId(request.sessionId());
        String memoryId = ChatSessionKey.memoryId(userType, ownerId, sessionId);
        var lease = admission.acquire(userType, ownerId, memoryId);
        SseEmitter emitter;
        SseSender sender;
        try {
            emitter = new SseEmitter(properties.getEmitterTimeoutMs() + 1000L);
            sender = new SseSender(emitter, lease);
        } catch (Throwable e) { lease.close(); throw e; }

        try {
            if (!properties.isEnabled()) {
                sender.sendError("AI 功能未启用");
                sender.complete();
                return emitter;
            }

            if (properties.isMock()) {
                runMock(sender, sessionId, memoryId, userType, userName, request.message());
                return emitter;
            }

            AiChatModelFactory.BuiltModels models = modelFactory.models();
            if (models == null) {
                sender.sendError("未配置模型，请先在 AI 设置中配置");
                sender.complete();
                return emitter;
            }

            ContentRetriever retriever = knowledgeService.retriever(userType);

            TokenStream stream = "settlement".equals(userType)
                ? buildSettlementStream(models, retriever, token, memoryId, request.message(), sender)
                : buildParkStream(models, retriever, memoryId, request.message(), parkUser);

            if (!sender.isAlive()) { sender.complete(); return emitter; }
            // 先加载历史，再落本轮消息，避免首次回放把当前消息重复注入。
            chatRecordService.save(memoryId, userType, userName, "user", request.message());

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
                        chatRecordService.save(memoryId, userType, userName, "assistant", answer);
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
            String token, String sessionId, String message, SseSender sender) {
        // 报修起草工具：payload 写 holder 后立刻通过回调发射 confirm 事件；
        // 回调执行在 LangChain4j 回调线程，SseSender 内部已做同步与断开保护
        RepairTools repairTools = new RepairTools(
            new RepairDraftHolder(),
            payload -> sender.sendConfirm("repair:create", payload)
        );
        AiServices<SettlementAssistant> builder = AiServices.builder(SettlementAssistant.class)
            .streamingChatModel(models.chatModel())
            .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(MEMORY_MAX_MESSAGES)
                .chatMemoryStore(memoryStore)
                .build())
            .tools(new SettlementTools(settlementService, token), repairTools);
        if (retriever != null) {
            builder.contentRetriever(retriever);
        }
        return builder.build().chat(sessionId, message);
    }

    /**
     * mock 模式：逐字吐出固定文案，供无模型 Key 环境联调前端流式渲染。
     * 企业端消息含报修关键词时，改用报修场景文案并额外发射 confirm 事件（演示 payload），
     * 用于联调「AI 起草 → 人确认 → 走现有接口提交」全链路。
     */
    private void runMock(SseSender sender, String sessionId, String memoryId, String userType, String userName, String message) {
        boolean repairScene = "settlement".equals(userType) && containsRepairKeyword(message);
        String reply = repairScene ? MOCK_REPAIR_REPLY : MOCK_REPLY;
        mockExecutor.submit(() -> {
            try {
                if (!sender.isAlive()) return;
                chatRecordService.save(memoryId, userType, userName, "user", message);
                for (int i = 0; i < reply.length(); i++) {
                    if (!sender.sendDelta(String.valueOf(reply.charAt(i)))) {
                        return; // 客户端已断开
                    }
                    Thread.sleep(MOCK_DELTA_INTERVAL_MS);
                }
                if (repairScene) {
                    sender.sendConfirm("repair:create", mockRepairPayload(message));
                }
                chatRecordService.save(memoryId, userType, userName, "assistant", reply);
                sender.sendDone(sessionId);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                log.warn("AI 演示请求执行失败", e);
                sender.sendError("AI 服务暂不可用，请稍后重试");
            } finally {
                sender.complete();
            }
        });
    }

    private static boolean containsRepairKeyword(String message) {
        if (message == null) {
            return false;
        }
        for (String keyword : MOCK_REPAIR_KEYWORDS) {
            if (message.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * mock 报修演示 payload：字段与 POST /api/settlement/repairs/submit 请求体对齐
     * （location 为展示用附加字段）。
     */
    private static Map<String, Object> mockRepairPayload(String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("repairType", "ac");
        payload.put("content", message);
        payload.put("location", "三楼");
        payload.put("reporter", "测试");
        payload.put("phone", "13800000000");
        return payload;
    }

    @Override public void destroy() { deadlines.shutdownNow(); mockExecutor.shutdownNow(); }

    /**
     * SSE 发送器：把事件 JSON 写入 SseEmitter，处理客户端断开与并发发送。
     */
    private final class SseSender {

        private final SseEmitter emitter;
        private final AtomicBoolean alive = new AtomicBoolean(true);
        private final AtomicBoolean workFinished = new AtomicBoolean(false);

        private final AiAdmissionLimiter.Lease lease;
        private final java.util.concurrent.ScheduledFuture<?> deadline;
        private final java.util.concurrent.ScheduledFuture<?> hardDeadline;

        private SseSender(SseEmitter emitter, AiAdmissionLimiter.Lease lease) {
            this.emitter = emitter;
            this.lease = lease;
            emitter.onCompletion(() -> alive.set(false));
            // 容器超时仅作兜底：此时 ResponseBodyEmitter 已不可写。
            emitter.onTimeout(this::completeConnection);
            emitter.onError(error -> alive.set(false));
            deadline = deadlines.schedule(() -> {
                sendError("AI 请求超时，请稍后重试");
                // 只结束连接；真实模型仍运行时不能提前归还准入名额。
                completeConnection();
            }, properties.getEmitterTimeoutMs(), java.util.concurrent.TimeUnit.MILLISECONDS);
            // 连接关闭不代表模型/数据库工作已结束。无法确认取消时只能告警，不能提前释放名额。
            hardDeadline = deadlines.schedule(() -> {
                if (workFinished.get()) return;
                log.warn("AI 后台工作超过告警阈值（{}ms）仍未结束，保留准入名额等待实际结束",
                    properties.getHardRequestTimeoutMs());
                completeConnection();
            }, properties.getHardRequestTimeoutMs(), java.util.concurrent.TimeUnit.MILLISECONDS);
        }

        boolean sendDelta(String content) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "delta");
            event.put("content", content);
            return send(event);
        }

        void sendDone(String sessionId) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "done");
            event.put("sessionId", sessionId);
            send(event);
        }

        void sendSources(java.util.List<com.medicalvalley.server.ai.modules.KnowledgeSource> sources) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "sources");
            event.put("sources", sources);
            send(event);
        }

        void sendError(String message) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "error");
            event.put("message", message);
            send(event);
        }

        /**
         * 发射确认事件（如报修起草表单）。payload 与对应业务提交接口请求体对齐。
         * @param action 动作标识（如 repair:create）
         * @param payload 表单数据
         */
        boolean sendConfirm(String action, Map<String, Object> payload) {
            Map<String, Object> event = new LinkedHashMap<>();
            event.put("type", "confirm");
            event.put("action", action);
            event.put("payload", payload);
            return send(event);
        }

        boolean isAlive() { return alive.get(); }

        void complete() {
            if (!workFinished.compareAndSet(false, true)) return;
            alive.set(false);
            deadline.cancel(false);
            hardDeadline.cancel(false);
            lease.close();
            completeConnection();
        }

        private void completeConnection() {
            alive.set(false);
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // 连接已关闭
            }
        }

        private boolean send(Map<String, Object> event) {
            if (!alive.get()) {
                return false;
            }
            synchronized (emitter) {
                try {
                    emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(event)));
                    return true;
                } catch (Exception e) {
                    alive.set(false);
                    return false;
                }
            }
        }
    }
}

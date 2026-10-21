package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiTrafficProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 无模型配置时的本地流式演示回复。 */
final class AiMockChatService {

    private static final Logger log = LoggerFactory.getLogger(AiMockChatService.class);

    /** mock 模式的固定回复文案（无模型 Key 环境供前端流式联调） */
    private static final String MOCK_REPLY =
        "您好，我是园区智能助手（当前为演示模式，未连接真实大模型）。"
        + "我可以帮您查询入驻申请进度、合同信息和报修工单状态，"
        + "也可以解答入驻流程、收费标准、报修指引等常见问题。"
        + "在 AI 设置中配置真实模型后，这些能力将由大模型驱动。"
        + "本条回复为 mock 数据，仅用于前端流式输出联调。";

    private static final String MOCK_REPAIR_REPLY =
        "收到您的报修诉求（当前为演示模式，未连接真实大模型）。"
        + "已根据您的描述生成待确认报修表单，请核对类型、内容、联系人与电话后确认提交。"
        + "本条回复及表单为 mock 数据，仅用于前端联调。";

    private static final String MOCK_APPLY_REPLY =
        "收到您的入驻申请意向（当前为演示模式，未连接真实大模型）。"
        + "已根据您提供的信息生成待确认入驻申请表单，请核对企业名称、联系人、联系电话及行业规模后确认提交。"
        + "本条回复及表单为 mock 数据，仅用于前端联调。";

    private static final long MOCK_DELTA_INTERVAL_MS = 20;
    private static final String[] MOCK_REPAIR_KEYWORDS = {"报修", "漏水", "坏了", "维修", "故障"};
    private static final String[] MOCK_APPLY_KEYWORDS = {"入驻"};

    private final ChatRecordService chatRecordService;
    private final AiConversationService conversationService;
    private final ExecutorService mockExecutor;

    AiMockChatService(ChatRecordService chatRecordService, AiConversationService conversationService,
                      AiTrafficProperties traffic) {
        this.chatRecordService = chatRecordService;
        this.conversationService = conversationService;
        this.mockExecutor = Executors.newFixedThreadPool(traffic.getGlobalConcurrency(), runnable -> {
            Thread thread = new Thread(runnable, "ai-mock-stream");
            thread.setDaemon(true);
            return thread;
        });
    }

    /** mock 模式逐字输出，并持久化双端会话及可确认的演示动作。 */
    void run(AiSseSender sender, String sessionId, String memoryId, String userType,
             String userName, String ownerId, String message) {
        boolean applyScene = "settlement".equals(userType) && containsKeyword(message, MOCK_APPLY_KEYWORDS);
        boolean repairScene = !applyScene && "settlement".equals(userType) && containsKeyword(message, MOCK_REPAIR_KEYWORDS);
        String reply = applyScene ? MOCK_APPLY_REPLY : repairScene ? MOCK_REPAIR_REPLY : MOCK_REPLY;
        mockExecutor.submit(() -> {
            try {
                if (!sender.isAlive()) return;
                if ("settlement".equals(userType)) {
                    conversationService.recordMessage(sessionId, Long.parseLong(ownerId), userName, "user", message);
                } else {
                    chatRecordService.save(memoryId, userType, userName, "user", message);
                }
                for (int i = 0; i < reply.length(); i++) {
                    if (!sender.sendDelta(String.valueOf(reply.charAt(i)))) {
                        return;
                    }
                    Thread.sleep(MOCK_DELTA_INTERVAL_MS);
                }
                if ("settlement".equals(userType)) {
                    conversationService.recordMessage(sessionId, Long.parseLong(ownerId), userName, "assistant", reply);
                    if (applyScene) {
                        Map<String, Object> payload = mockApplyPayload();
                        String eventId = conversationService.recordEvent(
                            sessionId, Long.parseLong(ownerId), userName, "apply:create", payload);
                        sender.sendConfirm("apply:create", payload, eventId);
                    } else if (repairScene) {
                        Map<String, Object> payload = mockRepairPayload(message);
                        String eventId = conversationService.recordEvent(
                            sessionId, Long.parseLong(ownerId), userName, "repair:create", payload);
                        sender.sendConfirm("repair:create", payload, eventId);
                    }
                } else {
                    chatRecordService.save(memoryId, userType, userName, "assistant", reply);
                }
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

    private static boolean containsKeyword(String message, String[] keywords) {
        if (message == null) return false;
        for (String keyword : keywords) {
            if (message.contains(keyword)) return true;
        }
        return false;
    }

    /** mock 入驻申请演示 payload：字段与 POST /api/settlement/apply/submit 请求体对齐。 */
    private static Map<String, Object> mockApplyPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("enterpriseName", "示例医疗科技有限公司");
        payload.put("contactName", "张三");
        payload.put("contactPhone", "13800000000");
        payload.put("industry", "生物医药");
        payload.put("scale", "50人以下");
        payload.put("address", "A栋301");
        payload.put("description", "专注体外诊断试剂研发");
        return payload;
    }

    /** mock 报修演示 payload：字段与 POST /api/settlement/repairs/submit 请求体对齐。 */
    private static Map<String, Object> mockRepairPayload(String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("repairType", "ac");
        payload.put("content", message);
        payload.put("location", "三楼");
        payload.put("reporter", "测试");
        payload.put("phone", "13800000000");
        return payload;
    }

    void shutdownNow() {
        mockExecutor.shutdownNow();
    }
}

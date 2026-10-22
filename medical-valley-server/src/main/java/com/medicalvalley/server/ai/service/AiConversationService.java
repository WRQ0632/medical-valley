package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.medicalvalley.server.ai.mapper.AiChatRecordMapper;
import com.medicalvalley.server.ai.mapper.AiConversationMapper;
import com.medicalvalley.server.ai.modules.AiConversationEntry;
import com.medicalvalley.server.ai.modules.AiConversationSummary;
import com.medicalvalley.server.modules.settlement.ApplyTaskItem;
import com.medicalvalley.server.service.ApplyTaskService;
import com.medicalvalley.server.service.SettlementService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 企业端助手会话元数据和可恢复历史；所有读写均按认证账号 ID 隔离。 */
@Service
public class AiConversationService {
    private static final TypeReference<Map<String, Object>> PAYLOAD_TYPE = new TypeReference<>() {};

    private final SettlementService settlement;
    private final AiConversationMapper conversations;
    private final AiChatRecordMapper records;
    private final ChatRecordService chatRecordService;
    private final ApplyTaskService applyTasks;
    private final ObjectMapper json;

    public AiConversationService(SettlementService settlement, AiConversationMapper conversations,
            AiChatRecordMapper records, ChatRecordService chatRecordService,
            ApplyTaskService applyTasks, ObjectMapper json) {
        this.settlement = settlement;
        this.conversations = conversations;
        this.records = records;
        this.chatRecordService = chatRecordService;
        this.applyTasks = applyTasks;
        this.json = json;
    }

    /** 保存文本到记忆记录和可展示历史，并更新列表标题/摘要。
     * @param externalSessionId 外部会话 UUID
     * @param ownerUserId 已认证的企业用户 ID
     * @param userName 用户名称
     * @param role 消息角色，仅允许 user 或 assistant
     * @param content 消息正文
     */
    @Transactional
    public void recordMessage(String externalSessionId, long ownerUserId, String userName,
                              String role, String content) {
        String sessionId = requireSessionId(externalSessionId);
        if (!List.of("user", "assistant").contains(role)) throw new IllegalArgumentException("无效的对话消息类型");
        String safeContent = content == null ? "" : content;
        String title = "user".equals(role) ? listText(safeContent, 48) : "新对话";
        if (title.isBlank()) title = "新对话";
        ensureConversation(sessionId, ownerUserId, title, listText(safeContent, 180));

        String memoryId = ChatSessionKey.memoryId("settlement", String.valueOf(ownerUserId), sessionId);
        chatRecordService.saveConversationMessage(memoryId, sessionId, ownerUserId,
            userName == null ? "" : userName, role, safeContent);
        conversations.touch(sessionId, ownerUserId, title, listText(safeContent, 180));
    }

    /** 保存已由助手确认的结构化卡片事件，事件 ID 用于后续关联业务任务或结果。
     * @param externalSessionId 外部会话 UUID
     * @param ownerUserId 已认证的企业用户 ID
     * @param userName 用户名称
     * @param eventType 卡片事件类型
     * @param payload 卡片数据
     * @return 新事件 ID
     */
    @Transactional
    public String recordEvent(String externalSessionId, long ownerUserId, String userName,
                              String eventType, Map<String, Object> payload) {
        String sessionId = requireOwnedConversation(externalSessionId, ownerUserId);
        if (!List.of("apply:create", "repair:create").contains(eventType)) {
            throw new IllegalArgumentException("不支持的助手卡片类型");
        }
        String eventId = UUID.randomUUID().toString();
        chatRecordService.saveConversationEvent(
            ChatSessionKey.memoryId("settlement", String.valueOf(ownerUserId), sessionId),
            sessionId, ownerUserId, userName == null ? "" : userName, eventType, eventId, encode(payload));
        return eventId;
    }

    /** 查询当前企业账号最近的会话摘要。
     * @param token 当前企业用户会话令牌
     * @return 仅属于当前账号的会话摘要
     */
    public List<AiConversationSummary> list(String token) {
        return conversations.listRecent(owner(token));
    }

    /** 查询本人会话的消息与结构化事件，拒绝读取其他账号的会话。
     * @param token 当前企业用户会话令牌
     * @param externalSessionId 客户端会话 ID
     * @return 按记录顺序排列的会话内容
     */
    public List<AiConversationEntry> entries(String token, String externalSessionId) {
        long ownerUserId = owner(token);
        String sessionId = requireOwnedConversation(externalSessionId, ownerUserId);
        return records.listConversationEntries(ownerUserId, sessionId).stream()
            .map(row -> new AiConversationEntry(row.id(), row.role(), row.content(), row.eventType(),
                row.eventId(), decode(row.eventPayload()), row.createdAt()))
            .toList();
    }

    /** 将入驻卡片绑定到本人已保存的持久办理任务。
     * @param token 当前企业用户会话令牌
     * @param externalSessionId 外部会话 UUID
     * @param eventId 入驻卡片事件 ID
     * @param taskId 办理任务 ID
     */
    @Transactional
    public void linkApplyTask(String token, String externalSessionId, String eventId, String taskId) {
        long ownerUserId = owner(token);
        String sessionId = requireOwnedConversation(externalSessionId, ownerUserId);
        var event = requireEvent(ownerUserId, sessionId, eventId, "apply:create");
        ApplyTaskItem task = applyTasks.get(token, taskId);
        if (task == null) throw new IllegalArgumentException("办理任务不存在或无权访问");
        ObjectNode payload = objectPayload(event.eventPayload());
        payload.put("taskId", task.id());
        updateEvent(ownerUserId, sessionId, eventId, payload);
    }

    /** 保存报修确认卡片的最终展示状态，业务工单仍由报修接口独立管理。
     * @param token 当前企业用户会话令牌
     * @param externalSessionId 外部会话 UUID
     * @param eventId 报修卡片事件 ID
     * @param status 卡片展示状态
     * @param repairNo 已创建工单的编号；未提交时为空
     */
    @Transactional
    public void updateRepairEvent(String token, String externalSessionId, String eventId,
                                  String status, String repairNo) {
        long ownerUserId = owner(token);
        String sessionId = requireOwnedConversation(externalSessionId, ownerUserId);
        var event = requireEvent(ownerUserId, sessionId, eventId, "repair:create");
        if (!List.of("pending", "submitted", "cancelled").contains(status)) {
            throw new IllegalArgumentException("无效的报修卡片状态");
        }
        ObjectNode payload = objectPayload(event.eventPayload());
        payload.put("status", status);
        if ("submitted".equals(status) && repairNo != null && repairNo.length() <= 64) payload.put("repairNo", repairNo);
        else payload.remove("repairNo");
        updateEvent(ownerUserId, sessionId, eventId, payload);
    }

    private long owner(String token) {
        var user = settlement.getCurrentUser(token);
        if (user != null && user.passwordChangeRequired()) throw new com.medicalvalley.server.security.PasswordChangeRequiredException();
        if (user == null || user.enterpriseUserId() == null) throw new SecurityException("请先登录");
        return user.enterpriseUserId();
    }

    private String requireSessionId(String supplied) {
        String sessionId = ChatSessionKey.externalId(supplied);
        if (!sessionId.equals(supplied)) throw new IllegalArgumentException("无效的对话编号");
        return sessionId;
    }

    private String requireOwnedConversation(String supplied, long ownerUserId) {
        String sessionId = requireSessionId(supplied);
        var row = conversations.find(sessionId);
        if (row == null || row.ownerUserId() != ownerUserId) {
            throw new IllegalArgumentException("对话不存在或无权访问");
        }
        return sessionId;
    }

    private void ensureConversation(String sessionId, long ownerUserId, String title, String preview) {
        var row = conversations.find(sessionId);
        if (row == null) {
            try {
                conversations.insert(sessionId, ownerUserId, title, preview);
            } catch (DuplicateKeyException race) {
                row = conversations.find(sessionId);
                if (row == null) throw race;
            }
            if (row == null) return;
        }
        if (row.ownerUserId() != ownerUserId) throw new SecurityException("对话不属于当前企业账号");
    }

    private AiChatRecordMapper.EventRow requireEvent(long ownerUserId, String sessionId,
                                                     String eventId, String eventType) {
        var event = records.findConversationEvent(ownerUserId, sessionId, eventId);
        if (event == null || !eventType.equals(event.eventType())) {
            throw new IllegalArgumentException("对话卡片不存在或无权访问");
        }
        return event;
    }

    private void updateEvent(long ownerUserId, String sessionId, String eventId, ObjectNode payload) {
        if (records.updateConversationEvent(ownerUserId, sessionId, eventId, encode(payload)) != 1) {
            throw new IllegalArgumentException("对话卡片不存在或无权访问");
        }
    }

    private String listText(String value, int maxLength) {
        String normalized = value == null ? "" : value.replaceAll("\\s+", " ").trim();
        return normalized.length() <= maxLength ? normalized : normalized.substring(0, maxLength);
    }

    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("对话卡片数据格式错误"); }
    }

    private ObjectNode objectPayload(String value) {
        try {
            var node = json.readTree(value);
            if (node == null || !node.isObject()) throw new IllegalArgumentException("对话卡片数据格式错误");
            return (ObjectNode) node;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("对话卡片数据读取失败");
        }
    }

    private Map<String, Object> decode(String value) {
        if (value == null || value.isBlank()) return null;
        try { return json.readValue(value, PAYLOAD_TYPE); }
        catch (JsonProcessingException e) { throw new IllegalStateException("对话卡片数据读取失败"); }
    }
}

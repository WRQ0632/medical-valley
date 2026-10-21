package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.config.AiProperties;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * SSE 事件发送器，负责连接状态、截止时间与准入名额的生命周期。
 */
final class AiSseSender {

    private static final Logger log = LoggerFactory.getLogger(AiSseSender.class);

    private final SseEmitter emitter;
    private final ObjectMapper objectMapper;
    private final java.util.concurrent.ScheduledThreadPoolExecutor deadlines;
    private final AiProperties properties;
    private final AtomicBoolean alive = new AtomicBoolean(true);
    private final AtomicBoolean workFinished = new AtomicBoolean(false);

    private final AiAdmissionLimiter.Lease lease;
    private final java.util.concurrent.ScheduledFuture<?> deadline;
    private final java.util.concurrent.ScheduledFuture<?> hardDeadline;

    AiSseSender(SseEmitter emitter, AiAdmissionLimiter.Lease lease, ObjectMapper objectMapper,
                java.util.concurrent.ScheduledThreadPoolExecutor deadlines, AiProperties properties) {
        this.emitter = emitter;
        this.lease = lease;
        this.objectMapper = objectMapper;
        this.deadlines = deadlines;
        this.properties = properties;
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
     *
     * @param action  动作标识（如 repair:create）
     * @param payload 表单数据
     */
    boolean sendConfirm(String action, Map<String, Object> payload, String eventId) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", "confirm");
        event.put("action", action);
        event.put("payload", payload);
        event.put("eventId", eventId);
        return send(event);
    }

    boolean isAlive() {
        return alive.get();
    }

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

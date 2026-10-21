package com.medicalvalley.server.ai.service;

import com.medicalvalley.server.ai.config.AiTrafficProperties;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** 单进程准入：滑动窗口、账号与全局并发；不排队，不按客户端会话 ID 限流。 */
@Component
@EnableConfigurationProperties(AiTrafficProperties.class)
public class AiAdmissionLimiter {
    private static final class Bucket {
        final ArrayDeque<Long> accepted = new ArrayDeque<>();
        int active;
    }
    private final AiTrafficProperties settings;
    private final LongSupplier milliseconds;
    private final Map<String, Bucket> accounts = new HashMap<>();
    private final Set<String> sessions = new HashSet<>();
    private int active;
    private long lastCleanup;

    @org.springframework.beans.factory.annotation.Autowired
    public AiAdmissionLimiter(AiTrafficProperties settings) {
        this(settings, () -> System.nanoTime() / 1_000_000L);
    }
    AiAdmissionLimiter(AiTrafficProperties settings, LongSupplier milliseconds) {
        this.settings = settings;
        this.milliseconds = milliseconds;
        this.lastCleanup = milliseconds.getAsLong();
    }
    /** 校验滑动窗口和账号、会话、全局并发限制并占用配额。
     * @param scope 助手使用范围
     * @param ownerId 已认证的所有者 ID
     * @param memoryId 服务端派生的会话记忆键
     * @return 请求完成后必须关闭的配额租约
     * @throws AiTrafficRejectedException 超出请求频率或并发限制时抛出
     */
    public synchronized Lease acquire(String scope, String ownerId, String memoryId) {
        if (!Set.of("park", "settlement").contains(scope) || ownerId == null || ownerId.isBlank()
                || memoryId == null || memoryId.isBlank()) throw new IllegalArgumentException("无效的 AI 请求身份");
        long now = milliseconds.getAsLong();
        long window = settings.getWindowSeconds() * 1000L;
        if (now - lastCleanup >= window || accounts.size() >= settings.getMaxTrackedAccounts()) {
            accounts.values().removeIf(bucket -> { expire(bucket, now, window); return bucket.active == 0 && bucket.accepted.isEmpty(); });
            lastCleanup = now;
        }
        String key = scope + ":" + ownerId;
        Bucket bucket = accounts.get(key);
        if (bucket != null) {
            expire(bucket, now, window);
            if (bucket.accepted.size() >= settings.getRequestsPerWindow()) {
                int retry = (int) Math.max(1, (window - (now - bucket.accepted.getFirst()) + 999) / 1000);
                throw new AiTrafficRejectedException("AI 请求过于频繁，请在 " + retry + " 秒后重试", retry);
            }
            if (bucket.active >= settings.getPerAccountConcurrency())
                throw new AiTrafficRejectedException("您还有 AI 请求正在处理，请等待完成后重试", 1);
        }
        // 即使管理员调高账号并发，同一对话也不能并行改写聊天记忆。
        if (sessions.contains(memoryId)) throw new AiTrafficRejectedException("该对话正在处理，请等待完成后重试", 1);
        if (active >= settings.getGlobalConcurrency())
            throw new AiTrafficRejectedException("AI 服务繁忙，请稍后重试", 1);
        if (bucket == null) {
            if (accounts.size() >= settings.getMaxTrackedAccounts())
                throw new AiTrafficRejectedException("AI 服务繁忙，请稍后重试", 1);
            bucket = new Bucket();
            accounts.put(key, bucket);
        }
        bucket.accepted.addLast(now);
        bucket.active++;
        active++;
        sessions.add(memoryId);
        return new Lease(bucket, memoryId);
    }
    private void expire(Bucket bucket, long now, long window) {
        while (!bucket.accepted.isEmpty() && now - bucket.accepted.getFirst() >= window) bucket.accepted.removeFirst();
    }
    private synchronized void release(Bucket bucket, String memoryId) {
        bucket.active--;
        active--;
        sessions.remove(memoryId);
    }
    synchronized int activeRequests() { return active; }
    synchronized int trackedAccounts() { return accounts.size(); }

    /** 单次准入请求持有的配额；关闭后释放账号、会话和全局并发计数。 */
    public final class Lease implements AutoCloseable {
        private final Bucket bucket;
        private final String memoryId;
        private final AtomicBoolean closed = new AtomicBoolean();
        private Lease(Bucket bucket, String memoryId) { this.bucket = bucket; this.memoryId = memoryId; }
        /** 幂等释放本次请求占用的并发配额。 */
        @Override public void close() { if (closed.compareAndSet(false, true)) release(bucket, memoryId); }
    }
}

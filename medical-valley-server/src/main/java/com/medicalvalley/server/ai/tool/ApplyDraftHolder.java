package com.medicalvalley.server.ai.tool;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 入驻申请草稿持有者（每请求一个实例）。
 * 工具执行在 LangChain4j 的回调线程，SSE 确认事件发射可能跨线程，
 * 故用 AtomicReference 保证 payload 写入的安全发布。
 */
public class ApplyDraftHolder {

    private final AtomicReference<Map<String, Object>> draft = new AtomicReference<>();

    /**
     * 存入入驻申请草稿 payload。
     * @param payload 与 POST /api/settlement/apply/submit 请求体对齐的字段
     */
    public void set(Map<String, Object> payload) {
        draft.set(payload);
    }

    /**
     * 取出入驻申请草稿 payload。
     * @return payload；未生成时返回 null
     */
    public Map<String, Object> get() {
        return draft.get();
    }
}

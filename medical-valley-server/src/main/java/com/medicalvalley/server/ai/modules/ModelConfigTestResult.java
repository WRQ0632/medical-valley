package com.medicalvalley.server.ai.modules;

/**
 * 模型连通性测试结果。
 * @param success 是否连通
 * @param message 结果说明（失败时含原因）
 * @param latencyMs 耗时（毫秒）
 */
public record ModelConfigTestResult(boolean success, String message, long latencyMs) {
}

package com.medicalvalley.server.ai.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/** 客户端会话 ID 只用于关联轮次，数据库与记忆键绑定服务端认证身份。 */
public final class ChatSessionKey {
    private ChatSessionKey() {}

    /** 规范化客户端会话 UUID；未提供时创建新 UUID。
     * @param supplied 客户端提交的会话 ID
     * @return 规范格式的 UUID
     */
    public static String externalId(String supplied) {
        if (supplied == null || supplied.isBlank()) return UUID.randomUUID().toString();
        try {
            String canonical = UUID.fromString(supplied).toString();
            if (!canonical.equalsIgnoreCase(supplied)) throw new IllegalArgumentException();
            return canonical;
        } catch (IllegalArgumentException e) { throw new IllegalArgumentException("无效的对话编号，请新建对话"); }
    }
    /** 将管理端/企业端身份和外部会话 ID 派生为不含明文身份的记忆键。
     * @param scope 助手使用范围
     * @param ownerId 服务端认证得到的所有者 ID
     * @param externalId 已规范化的会话 UUID
     * @return SHA-256 十六进制记忆键
     */
    public static String memoryId(String scope, String ownerId, String externalId) {
        if (!java.util.List.of("park", "settlement").contains(scope) || ownerId == null || ownerId.isBlank())
            throw new SecurityException("缺少对话身份");
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((scope + ":" + ownerId + ":" + externalId).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

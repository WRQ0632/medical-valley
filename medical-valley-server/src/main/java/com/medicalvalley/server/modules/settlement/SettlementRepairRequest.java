package com.medicalvalley.server.modules.settlement;

import jakarta.validation.constraints.*;

/**
 * 企业端报修请求；请求 ID 用于识别重试并保证同一请求不会重复创建工单。
 *
 * @param repairType 报修类别
 * @param content 故障描述
 * @param reporter 报修人
 * @param phone 联系电话
 * @param requestId 客户端生成并在重试时复用的请求标识
 * @author Medical Valley
 * @date 2026/10/16
 */
public record SettlementRepairRequest(
    @NotBlank @Pattern(regexp="water|ac|fire|access|other") String repairType,
    @NotBlank @Size(max=255) String content,
    @NotBlank @Size(max=32) String reporter,
    @NotBlank @Pattern(regexp="^1\\d{10}$") String phone,
    @NotBlank @Pattern(regexp="(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$") String requestId
) {
    /** 为 Java 调用方保留兼容构造；HTTP 请求仍须显式传入可复用的 {@code requestId}。 */
    public SettlementRepairRequest(String repairType,String content,String reporter,String phone) {
        this(repairType,content,reporter,phone,java.util.UUID.randomUUID().toString());
    }
}

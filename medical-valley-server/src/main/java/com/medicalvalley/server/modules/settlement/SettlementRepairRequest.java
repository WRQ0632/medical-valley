package com.medicalvalley.server.modules.settlement;

import jakarta.validation.constraints.*;

public record SettlementRepairRequest(
    @NotBlank @Pattern(regexp="water|ac|fire|access|other") String repairType,
    @NotBlank @Size(max=255) String content,
    @NotBlank @Size(max=32) String reporter,
    @NotBlank @Pattern(regexp="^1\\d{10}$") String phone,
    @NotBlank @Pattern(regexp="(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$") String requestId
) {
    // 保留 Java 调用方源兼容；HTTP 请求仍必须显式传入稳定 requestId。
    public SettlementRepairRequest(String repairType,String content,String reporter,String phone) {
        this(repairType,content,reporter,phone,java.util.UUID.randomUUID().toString());
    }
}

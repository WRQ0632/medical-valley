package com.medicalvalley.server.modules.settlement;

public record SettlementRepairRequest(
    String repairType,
    String content,
    String reporter,
    String phone
) {
}

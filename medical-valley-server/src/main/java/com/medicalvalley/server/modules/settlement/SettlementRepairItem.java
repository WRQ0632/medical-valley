package com.medicalvalley.server.modules.settlement;

public record SettlementRepairItem(
    long id,
    String repairNo,
    String type,
    String content,
    String reporter,
    String phone,
    String submitTime,
    String status,
    String handler,
    int progress
) {
}

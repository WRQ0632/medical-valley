package com.medicalvalley.server.modules.settlement;

public record SettlementApplyItem(
    long id,
    String applyNo,
    String enterpriseName,
    String contactName,
    String contactPhone,
    String industry,
    String scale,
    String address,
    String description,
    String status,
    String submitTime
) {
}

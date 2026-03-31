package com.medicalvalley.server.modules.repair;

public record RepairItem(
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

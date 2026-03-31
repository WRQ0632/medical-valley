package com.medicalvalley.server.modules.enterprise;

public record EnterpriseItem(
    long id,
    String name,
    String industry,
    String scale,
    int scaleValue,
    String contact,
    String phone,
    String status,
    String entryDate
) {
}

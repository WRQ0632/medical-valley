package com.medicalvalley.server.modules.apply;

public record ApplyItem(
    long id,
    String applyNo,
    String name,
    String contact,
    String phone,
    String applyDate,
    String status,
    String reason
) {
}

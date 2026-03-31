package com.medicalvalley.server.modules.settlement;

public record SettlementApplyRequest(
    String contactName,
    String phone
) {}
package com.medicalvalley.server.modules.settlement;

public record SettlementRegisterRequest(
    String account,
    String password,
    String enterpriseName,
    String contactName,
    String phone
) {}
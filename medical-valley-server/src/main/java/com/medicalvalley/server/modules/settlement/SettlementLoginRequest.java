package com.medicalvalley.server.modules.settlement;

public record SettlementLoginRequest(
    String account,
    String password
) {}
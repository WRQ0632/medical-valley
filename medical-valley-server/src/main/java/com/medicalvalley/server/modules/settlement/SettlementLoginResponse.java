package com.medicalvalley.server.modules.settlement;

public record SettlementLoginResponse(
    String token,
    SettlementAuthUser user,
    Long applyId
) {}
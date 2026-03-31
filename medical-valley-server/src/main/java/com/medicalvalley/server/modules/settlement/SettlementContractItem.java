package com.medicalvalley.server.modules.settlement;

public record SettlementContractItem(
    long id,
    String contractNo,
    String enterpriseName,
    String contractType,
    String signingDate,
    String expireDate,
    String status,
    int amount
) {
}

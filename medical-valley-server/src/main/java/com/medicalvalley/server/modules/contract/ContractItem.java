package com.medicalvalley.server.modules.contract;

public record ContractItem(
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

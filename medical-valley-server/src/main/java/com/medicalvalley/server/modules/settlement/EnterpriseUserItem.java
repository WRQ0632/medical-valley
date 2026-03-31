package com.medicalvalley.server.modules.settlement;

public record EnterpriseUserItem(
    Long id,
    String account,
    String passwordHash,
    String enterpriseName,
    String contactName,
    String phone,
    String status,
    Long applyId,
    String lastLogin
) {}
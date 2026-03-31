package com.medicalvalley.server.modules.dict;

public record DictItem(
    String type,
    String code,
    String label,
    int sortOrder
) {}

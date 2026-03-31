package com.medicalvalley.server.modules.auth;

public record AdminAuthRecord(
    long id,
    String account,
    String passwordHash,
    String name,
    String role,
    String department,
    String status
) {}
package com.medicalvalley.server.modules.admin;

public record AdminItem(
    long id,
    String account,
    String name,
    String role,
    String department,
    String phone,
    String lastLogin,
    String status
) {
}

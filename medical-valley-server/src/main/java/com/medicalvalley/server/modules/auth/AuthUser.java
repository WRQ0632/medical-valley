package com.medicalvalley.server.modules.auth;

import java.util.Set;

/**
 * 登录用户信息。
 * role: super | park | property
 * @param name 用户名称
 * @param role 用户角色
 */
public record AuthUser(String name, String role, Long userId) {

    public AuthUser(String name, String role) { this(name, role, null); }

    private static final Set<String> SUPER_PERMISSIONS = Set.of(
        "space:view", "space:create", "space:update", "space:delete", "space:allocate",
        "apply:view", "apply:create", "apply:update", "apply:delete",
        "enterprise:view", "enterprise:create", "enterprise:update", "enterprise:delete",
        "contract:view", "contract:create", "contract:update", "contract:delete",
        "parking:view", "parking:create", "parking:update", "parking:delete", "parking:assign",
        "repair:view", "repair:create", "repair:update", "repair:delete", "repair:process",
        "notice:view", "notice:create", "notice:update", "notice:delete", "notice:publish",
        "feedback:view", "feedback:create", "feedback:update", "feedback:delete", "feedback:reply",
        "admin:view", "admin:create", "admin:update", "admin:delete"
    );

    private static final Set<String> PARK_PERMISSIONS = Set.of(
        "space:view", "space:create", "space:update", "space:delete", "space:allocate",
        "apply:view", "apply:create", "apply:update", "apply:delete",
        "enterprise:view", "enterprise:create", "enterprise:update", "enterprise:delete",
        "contract:view", "contract:create", "contract:update", "contract:delete",
        "parking:view", "parking:create", "parking:update", "parking:delete", "parking:assign",
        "repair:view", "repair:create", "repair:update", "repair:delete", "repair:process",
        "notice:view", "notice:create", "notice:update", "notice:delete", "notice:publish",
        "feedback:view", "feedback:create", "feedback:update", "feedback:delete", "feedback:reply"
    );

    private static final Set<String> PROPERTY_PERMISSIONS = Set.of(
        "space:view",
        "apply:view",
        "enterprise:view",
        "contract:view",
        "parking:view", "parking:create", "parking:update", "parking:assign",
        "repair:view", "repair:create", "repair:process",
        "notice:view",
        "feedback:view", "feedback:create", "feedback:reply"
    );

    public Set<String> permissions() {
        return switch (role) {
            case "super" -> SUPER_PERMISSIONS;
            case "park" -> PARK_PERMISSIONS;
            case "property" -> PROPERTY_PERMISSIONS;
            default -> Set.of();
        };
    }
}

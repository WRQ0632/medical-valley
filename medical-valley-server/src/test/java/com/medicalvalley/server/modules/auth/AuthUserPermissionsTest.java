package com.medicalvalley.server.modules.auth;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 三角色权限集快照。
 * 该矩阵是唯一权限事实来源，前端 usePermission.ts 必须与本快照保持一致；
 * 修改任一角色权限时同步更新本测试与前端配置。
 */
class AuthUserPermissionsTest {

    private static final Set<String> SUPER = Set.of(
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

    private static final Set<String> PARK = Set.of(
        "space:view", "space:create", "space:update", "space:delete", "space:allocate",
        "apply:view", "apply:create", "apply:update", "apply:delete",
        "enterprise:view", "enterprise:create", "enterprise:update", "enterprise:delete",
        "contract:view", "contract:create", "contract:update", "contract:delete",
        "parking:view", "parking:create", "parking:update", "parking:delete", "parking:assign",
        "repair:view", "repair:create", "repair:update", "repair:delete", "repair:process",
        "notice:view", "notice:create", "notice:update", "notice:delete", "notice:publish",
        "feedback:view", "feedback:create", "feedback:update", "feedback:delete", "feedback:reply"
    );

    private static final Set<String> PROPERTY = Set.of(
        "space:view",
        "apply:view",
        "enterprise:view",
        "contract:view",
        "parking:view", "parking:create", "parking:update", "parking:assign",
        "repair:view", "repair:create", "repair:process",
        "notice:view",
        "feedback:view", "feedback:create", "feedback:reply"
    );

    @Test void superHasFullPermissionSet() {
        assertEquals(SUPER, new AuthUser("管理员", "super", 1L).permissions());
    }

    @Test void parkHasAllButAdminPermissions() {
        assertEquals(PARK, new AuthUser("运营", "park", 1L).permissions());
    }

    @Test void propertyIsReadOnlyPlusParkingAndRepairHandling() {
        assertEquals(PROPERTY, new AuthUser("物业", "property", 1L).permissions());
    }

    @Test void unknownRoleHasNoPermissions() {
        assertTrue(new AuthUser("访客", "guest", 1L).permissions().isEmpty());
    }
}

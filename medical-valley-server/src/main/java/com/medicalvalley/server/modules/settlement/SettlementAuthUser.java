package com.medicalvalley.server.modules.settlement;

import java.util.Set;

/**
 * 企业用户信息（入驻平台）。
 * 入驻企业只有查看权限，没有后台管理权限。
 * @param account 账号
 * @param enterpriseName 企业名称
 * @param enterpriseUserId 企业用户ID
 */
public record SettlementAuthUser(
    String account,
    String enterpriseName,
    Long enterpriseUserId
) {
    public Set<String> permissions() {
        // 入驻企业只有查看权限
        return Set.of(
            "space:view",
            "apply:view",
            "enterprise:view",
            "contract:view",
            "parking:view",
            "repair:view",
            "notice:view",
            "feedback:view",
            "feedback:create"
        );
    }
}

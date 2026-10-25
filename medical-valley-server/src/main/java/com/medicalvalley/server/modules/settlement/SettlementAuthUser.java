package com.medicalvalley.server.modules.settlement;

import java.util.Set;

/**
 * 企业用户信息（入驻平台）。
 * 企业用户可查看业务数据并创建反馈，不具备管理端管理权限。
 * @param account 账号
 * @param enterpriseName 企业名称
 * @param enterpriseUserId 企业用户ID
 * @param passwordChangeRequired 展示/上下文快照，不能替代账号持久状态
 */
public record SettlementAuthUser(
    String account,
    String enterpriseName,
    Long enterpriseUserId,
    boolean passwordChangeRequired
) {
    public SettlementAuthUser(String account, String enterpriseName, Long enterpriseUserId) { this(account, enterpriseName, enterpriseUserId, false); }

    /** 返回企业端只读及反馈创建权限，不包含管理端授权。 */
    public Set<String> permissions() {
        if (passwordChangeRequired) return Set.of();
        // 企业端只读业务权限与反馈创建权限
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

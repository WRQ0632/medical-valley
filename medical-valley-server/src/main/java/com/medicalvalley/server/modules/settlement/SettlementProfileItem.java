package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台企业资料数据。
 * @param account 账号
 * @param enterpriseName 企业名称
 * @param contactName 联系人姓名
 * @param phone 联系电话
 * @param status 状态
 * @param lastLogin 最后登录时间
 */
public record SettlementProfileItem(
    String account,
    String enterpriseName,
    String contactName,
    String phone,
    String status,
    String lastLogin,
    boolean enterpriseVerified
) {
}

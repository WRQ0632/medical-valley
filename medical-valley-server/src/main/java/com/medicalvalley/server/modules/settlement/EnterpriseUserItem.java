package com.medicalvalley.server.modules.settlement;

/**
 * 企业用户信息数据。
 * @param id 用户ID
 * @param account 账号
 * @param passwordHash 密码哈希
 * @param enterpriseName 企业名称
 * @param enterpriseId 关联企业ID（只有核验后用于数据访问）
 * @param contactName 联系人姓名
 * @param phone 联系电话
 * @param status 状态
 * @param applyId 申请ID
 * @param lastLogin 最后登录时间
 */
public record EnterpriseUserItem(
    Long id,
    String account,
    String passwordHash,
    String enterpriseName,
    Long enterpriseId,
    String contactName,
    String phone,
    String status,
    Long applyId,
    String lastLogin,
    boolean enterpriseVerified
) {}

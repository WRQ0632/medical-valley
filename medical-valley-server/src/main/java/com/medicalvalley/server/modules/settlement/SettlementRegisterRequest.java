package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台注册请求参数。
 * @param account 账号
 * @param password 密码
 * @param enterpriseName 企业名称
 * @param contactName 联系人姓名
 * @param phone 联系电话
 */
public record SettlementRegisterRequest(
    String account,
    String password,
    String enterpriseName,
    String contactName,
    String phone
) {}
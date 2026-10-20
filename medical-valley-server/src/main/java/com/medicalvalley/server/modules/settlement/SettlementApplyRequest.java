package com.medicalvalley.server.modules.settlement;

/**
 * 入驻表单与办理草稿共用的字段结构；正式提交由 SettlementService 统一校验完整性、格式和长度，草稿可不完整。
 * @param enterpriseName 企业名称
 * @param contactName 联系人姓名
 * @param contactPhone 联系电话
 * @param industry 所属行业
 * @param scale 企业规模
 * @param address 企业地址
 * @param description 企业简介
 */
public record SettlementApplyRequest(
    String enterpriseName,
    String contactName,
    String contactPhone,
    String industry,
    String scale,
    String address,
    String description
) {}

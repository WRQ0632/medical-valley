package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台申请提交请求参数（与企业端申请表单字段对齐）。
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

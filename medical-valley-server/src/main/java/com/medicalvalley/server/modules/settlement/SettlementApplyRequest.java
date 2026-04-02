package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台申请更新请求参数。
 * @param contactName 联系人姓名
 * @param phone 联系电话
 */
public record SettlementApplyRequest(
    String contactName,
    String phone
) {}
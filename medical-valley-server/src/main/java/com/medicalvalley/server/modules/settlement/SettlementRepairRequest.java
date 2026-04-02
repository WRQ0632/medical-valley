package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台维修申请请求参数。
 * @param repairType 维修类型
 * @param content 维修内容
 * @param reporter 报修人
 * @param phone 联系电话
 */
public record SettlementRepairRequest(
    String repairType,
    String content,
    String reporter,
    String phone
) {
}

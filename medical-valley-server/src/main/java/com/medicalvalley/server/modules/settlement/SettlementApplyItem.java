package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台申请记录数据。
 * @param id 申请ID
 * @param applyNo 申请编号
 * @param enterpriseName 企业名称
 * @param contactName 联系人姓名
 * @param contactPhone 联系电话
 * @param industry 行业
 * @param scale 规模
 * @param address 地址
 * @param description 描述
 * @param status 状态
 * @param reason 审核原因（驳回时展示给申请企业，无则为 null）
 * @param submitTime 提交时间
 */
public record SettlementApplyItem(
    long id,
    String applyNo,
    String enterpriseName,
    String contactName,
    String contactPhone,
    String industry,
    String scale,
    String address,
    String description,
    String status,
    String reason,
    String submitTime
) {
}

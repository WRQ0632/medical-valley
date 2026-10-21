package com.medicalvalley.server.modules.settlement;

/**
 * 入驻平台申请提交响应数据。
 * @param applyId 申请ID
 * @param applyNo 申请编号
 */
public record SettlementApplySubmitResponse(
    long applyId,
    String applyNo
) {}

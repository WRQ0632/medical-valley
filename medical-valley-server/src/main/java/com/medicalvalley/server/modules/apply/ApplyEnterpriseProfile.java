package com.medicalvalley.server.modules.apply;

/**
 * 申请单中的企业资料字段（审批通过自动建档时使用）。
 * @param industry 行业
 * @param scale 规模
 */
public record ApplyEnterpriseProfile(
    String industry,
    String scale
) {
}

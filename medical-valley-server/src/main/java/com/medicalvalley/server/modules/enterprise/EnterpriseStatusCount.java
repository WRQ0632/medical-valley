package com.medicalvalley.server.modules.enterprise;

/**
 * 按状态统计的企业数量。
 * @param status 企业状态（active / pending / expired）
 * @param count 企业数量
 */
public record EnterpriseStatusCount(
    String status,
    long count
) {
}

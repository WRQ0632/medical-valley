package com.medicalvalley.server.modules.enterprise;

/**
 * 按行业统计的企业数量。
 * @param industry 行业
 * @param count 企业数量
 */
public record EnterpriseIndustryCount(
    String industry,
    long count
) {
}

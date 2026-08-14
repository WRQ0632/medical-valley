package com.medicalvalley.server.modules.enterprise;

/**
 * 按规模统计的企业数量。
 * @param scale 规模标签
 * @param count 企业数量
 */
public record EnterpriseScaleCount(
    String scale,
    long count
) {
}

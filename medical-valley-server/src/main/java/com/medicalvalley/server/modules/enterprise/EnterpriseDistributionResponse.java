package com.medicalvalley.server.modules.enterprise;

import java.util.List;

/**
 * 企业分布统计数据。
 * 列表分页后，企业页的行业/规模分布图表与状态统计卡片不再依赖当前页数据，改由本接口全量聚合。
 * @param industries 各行业企业数量
 * @param scales 各规模企业数量
 * @param statuses 各状态企业数量
 */
public record EnterpriseDistributionResponse(
    List<EnterpriseIndustryCount> industries,
    List<EnterpriseScaleCount> scales,
    List<EnterpriseStatusCount> statuses
) {
}

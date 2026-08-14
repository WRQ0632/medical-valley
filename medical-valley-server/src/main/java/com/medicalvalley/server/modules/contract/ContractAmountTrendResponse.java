package com.medicalvalley.server.modules.contract;

import java.util.List;

/**
 * 合同金额月度趋势响应。
 * @param months 月份列表（格式：yyyy-MM，近12个月，含无数据月份）
 * @param amounts 对应月份的合同金额合计（单位：元，与 months 一一对应）
 */
public record ContractAmountTrendResponse(
    List<String> months,
    List<Long> amounts
) {
}

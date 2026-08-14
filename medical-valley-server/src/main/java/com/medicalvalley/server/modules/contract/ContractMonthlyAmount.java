package com.medicalvalley.server.modules.contract;

/**
 * 合同月度金额汇总数据。
 * @param month 月份（格式：yyyy-MM）
 * @param amount 当月签订合同总金额
 */
public record ContractMonthlyAmount(
    String month,
    long amount
) {
}

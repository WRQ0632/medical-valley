package com.medicalvalley.server.modules.contract;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 合同创建/更新请求参数。
 * @param contractNo 合同编号
 * @param enterpriseId 企业ID
 * @param contractType 合同类型
 * @param signingDate 签订日期
 * @param expireDate 到期日期
 * @param status 状态
 * @param amount 合同金额
 */
public record ContractUpsertRequest(
    @NotBlank(message = "合同编号不能为空") String contractNo,
    @NotNull(message = "企业不能为空") Long enterpriseId,
    @NotBlank(message = "合同类型不能为空") String contractType,
    @NotBlank(message = "签订日期不能为空") String signingDate,
    @NotBlank(message = "到期日期不能为空") String expireDate,
    @NotBlank(message = "状态不能为空") String status,
    @NotNull(message = "合同金额不能为空")
    @Min(value = 0, message = "合同金额不能为负数") Integer amount
) {
}

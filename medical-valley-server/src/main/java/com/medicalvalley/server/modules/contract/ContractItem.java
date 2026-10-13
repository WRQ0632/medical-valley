package com.medicalvalley.server.modules.contract;

/**
 * 合同信息数据。
 * @param id 合同ID
 * @param contractNo 合同编号
 * @param enterpriseId 关联企业ID
 * @param enterpriseName 企业名称
 * @param contractType 合同类型
 * @param signingDate 签订日期
 * @param expireDate 到期日期
 * @param status 状态
 * @param amount 合同金额
 */
public record ContractItem(
    long id,
    String contractNo,
    Long enterpriseId,
    String enterpriseName,
    String contractType,
    String signingDate,
    String expireDate,
    String status,
    int amount
) {
}

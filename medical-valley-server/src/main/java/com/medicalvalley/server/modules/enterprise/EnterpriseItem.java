package com.medicalvalley.server.modules.enterprise;

/**
 * 企业信息数据。
 * @param id 企业ID
 * @param name 企业名称
 * @param industry 行业
 * @param scale 规模标签
 * @param scaleValue 规模级别
 * @param contact 联系人
 * @param phone 联系电话
 * @param status 状态
 * @param entryDate 入驻日期
 */
public record EnterpriseItem(
    long id,
    String name,
    String industry,
    String scale,
    int scaleValue,
    String contact,
    String phone,
    String status,
    String entryDate
) {
}

package com.medicalvalley.server.modules.apply;

/**
 * 申请记录数据。
 * @param id 申请ID
 * @param applyNo 申请编号
 * @param name 企业名称
 * @param contact 联系人
 * @param phone 联系电话
 * @param applyDate 申请日期
 * @param status 状态
 * @param reason 申请原因
 */
public record ApplyItem(
    long id,
    String applyNo,
    String name,
    String contact,
    String phone,
    String applyDate,
    String status,
    String reason
) {
}

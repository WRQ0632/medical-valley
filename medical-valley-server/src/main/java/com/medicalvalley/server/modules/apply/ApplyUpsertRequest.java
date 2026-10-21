package com.medicalvalley.server.modules.apply;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 申请创建/更新请求参数。
 * @param name 企业名称
 * @param contact 联系人
 * @param phone 联系电话
 * @param applyDate 申请日期
 * @param status 状态
 * @param reason 申请原因
 * @param industry 所属行业（企业端提交时携带，管理端表单可不填）
 * @param scale 企业规模（同上）
 * @param address 企业地址（同上）
 * @param description 企业简介（同上）
 */
public record ApplyUpsertRequest(
    @NotBlank(message = "企业名称不能为空") String name,
    @NotBlank(message = "联系人不能为空") String contact,
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确") String phone,
    @NotBlank(message = "申请日期不能为空") String applyDate,
    @NotBlank(message = "状态不能为空") String status,
    @jakarta.validation.constraints.Size(max = 255, message = "审批依据或原因不能超过 255 字") String reason,
    String industry,
    String scale,
    String address,
    String description
) {
}

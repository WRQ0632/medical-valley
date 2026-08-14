package com.medicalvalley.server.modules.repair;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 维修工单创建/更新请求参数。
 * @param enterpriseName 所属企业名称（企业入驻端提交时填写，管理端可为空）
 * @param enterpriseId 所属企业ID（企业入驻端提交时自动带入，管理端可为空）
 * @param type 维修类型
 * @param content 维修内容
 * @param reporter 报修人
 * @param phone 联系电话
 * @param submitTime 提交时间
 * @param status 状态
 * @param handler 处理人
 * @param progress 处理进度
 */
public record RepairUpsertRequest(
    String enterpriseName,
    Long enterpriseId,
    @NotBlank(message = "报修类型不能为空") String type,
    @NotBlank(message = "报修内容不能为空") String content,
    @NotBlank(message = "报修人不能为空") String reporter,
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确") String phone,
    @NotBlank(message = "提交时间不能为空") String submitTime,
    @NotBlank(message = "状态不能为空") String status,
    String handler,
    @Min(value = 0, message = "进度不能小于0")
    @Max(value = 100, message = "进度不能大于100") Integer progress
) {
}

package com.medicalvalley.server.modules.enterprise;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 企业创建/更新请求参数。
 * @param name 企业名称
 * @param industry 行业
 * @param scale 规模标签
 * @param scaleValue 规模级别
 * @param contact 联系人
 * @param phone 联系电话
 * @param status 状态
 * @param entryDate 入驻日期
 */
public record EnterpriseUpsertRequest(
    @NotBlank(message = "企业名称不能为空") String name,
    @NotBlank(message = "行业不能为空") String industry,
    @NotBlank(message = "规模不能为空") String scale,
    @NotNull(message = "规模级别不能为空")
    @Min(value = 1, message = "规模级别无效")
    @Max(value = 4, message = "规模级别无效") Integer scaleValue,
    @NotBlank(message = "联系人不能为空") String contact,
    @NotBlank(message = "联系电话不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "联系电话格式不正确") String phone,
    @NotBlank(message = "状态不能为空") String status,
    @NotBlank(message = "入驻日期不能为空") String entryDate
) {
}
